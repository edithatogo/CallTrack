// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Map;
import java.util.Set;

public class RouteRulesDeliveryTest {
    private CallRecord call(long id, String number) {
        return new CallRecord(
                "fixture",
                Long.toString(id),
                1000 + id,
                60,
                1,
                "Synthetic caller",
                number,
                Integer.valueOf(1),
                null);
    }

    @Test
    public void redactedIntentIsCommittedBeforeInsertAndNeverRewrittenByALaterPolicy() {
        CallRecord call = call(1, "12345");
        DurableDeliveryTest.Store store = new DurableDeliveryTest.Store();
        SliceTest.Sink sink =
                new SliceTest.Sink() {
                    @Override
                    public long insert(long calendar, CallEvent event) {
                        DurableDelivery.Intent pending = store.get(call.key(), calendar);
                        assertEquals(DurableDelivery.State.IN_FLIGHT, pending.state);
                        assertEquals(event.fingerprint(), pending.payload.fingerprint());
                        assertFalse(event.title.contains("Synthetic caller"));
                        assertFalse(event.description.contains("12345"));
                        return super.insert(calendar, event);
                    }
                };
        DurableDelivery delivery = new DurableDelivery(store, sink);
        DurableDelivery.Operation first = new DurableDelivery.Operation("automatic", 1);
        assertEquals(
                DurableDelivery.Result.SAVED,
                delivery.deliver(call, 7, "UTC", first, () -> true, CallerDetails.NONE));
        assertEquals(CallIdentity.signature(call), store.get(call.key(), 7).sourceSignature);
        assertNull(store.get(call.key(), 7).payload);
        String saved = sink.rows.get(1L).fingerprint();
        assertEquals(
                DurableDelivery.Result.ALREADY_LOGGED,
                delivery.deliver(
                        call,
                        7,
                        "UTC",
                        new DurableDelivery.Operation("automatic", 2),
                        () -> true,
                        CallerDetails.FULL));
        assertEquals(saved, sink.rows.get(1L).fingerprint());
        assertEquals(1, sink.inserts);
        CallEvent original = sink.rows.get(1L);
        sink.rows.put(
                1L,
                new CallEvent(
                        "Human edit",
                        original.description,
                        original.start,
                        original.end,
                        original.timezone,
                        original.marker));
        assertEquals(
                DurableDelivery.Result.REVIEW_REQUIRED,
                delivery.deliver(call, 7, "UTC", first, () -> true, CallerDetails.NONE));
        assertEquals("Human edit", sink.rows.get(1L).title);
        assertEquals(1, sink.inserts);
    }

    @Test
    public void exclusionConsumesOnlyItsRouteAndRetryRetainsRedactedPayload() {
        PagedCallsTest.Source source = new PagedCallsTest.Source();
        source.rows.put(1L, call(1, "12345"));
        source.rows.put(2L, call(2, "54321"));
        RouteRules rules =
                new RouteRules(RouteSchedule.ALL, CallerDetails.NONE, 0, false, Set.of("12345"));
        ActivationControl control = new ActivationControl(new ActivationControlTest.Store());
        ActivationControl.Settings settings =
                control.activate(
                        Map.of(7L, Set.of(CallRecord.PHONE)),
                        "UTC",
                        1000,
                        true,
                        true,
                        true,
                        Map.of(),
                        Map.of(7L, rules));
        AutomaticDeliveryTest.Progress progress = new AutomaticDeliveryTest.Progress();
        DurableDeliveryTest.Store store = new DurableDeliveryTest.Store();
        SliceTest.Sink sink = new SliceTest.Sink();
        AutomaticDelivery runner =
                new AutomaticDelivery(control, source, progress, new DurableDelivery(store, sink));
        ScanDelivery.Batch batch = runner.run(settings, 10);
        assertTrue(batch.complete);
        assertEquals(1, batch.excluded);
        assertEquals(1, batch.delivered);
        assertNull(store.get(source.at(1).key(), 7));
        assertFalse(sink.rows.get(1L).title.contains("Synthetic caller"));
        assertFalse(sink.rows.get(1L).description.contains("54321"));
        assertEquals(0, runner.run(settings, 10).delivered);
        assertEquals(1, sink.inserts);
    }

    @Test
    public void anOldPendingIntentCannotBeReownedOrBroadenedByNewRules() {
        CallRecord call = call(1, "12345");
        DurableDeliveryTest.Store store = new DurableDeliveryTest.Store();
        store.crashAfter = DurableDelivery.State.READY;
        SliceTest.Sink sink = new SliceTest.Sink();
        DurableDelivery delivery = new DurableDelivery(store, sink);
        DurableDelivery.Operation old = new DurableDelivery.Operation("automatic", 1);
        assertThrows(
                DurableDeliveryTest.Crash.class,
                () -> delivery.deliver(call, 7, "UTC", old, () -> true, CallerDetails.NONE));
        assertEquals(
                DurableDelivery.Result.PAUSED,
                delivery.deliver(
                        call,
                        7,
                        "UTC",
                        new DurableDelivery.Operation("automatic", 2),
                        () -> true,
                        CallerDetails.FULL));
        assertEquals(0, sink.inserts);
        assertFalse(store.get(call.key(), 7).payload.description.contains("12345"));
        assertEquals(DurableDelivery.Result.SAVED, delivery.resume(call.key(), 7, old, () -> true));
        assertFalse(sink.rows.get(1L).description.contains("12345"));
        assertEquals(1, sink.inserts);
    }
}
