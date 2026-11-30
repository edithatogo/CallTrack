// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Synthetic in-memory qualification; these results do not establish provider or cloud delivery. */
public class RoutingRulesQualificationTest {
    private static final String NAME = "Synthetic route caller";
    private static final String APP = "org.calltrack.fixture";

    @Test
    public void independentPoliciesKeepCursorsAndCommittedPayloadsBoundToEachCalendar() {
        PagedCallsTest.Source source = new PagedCallsTest.Source();
        source.rows.put(1L, call(1, "11111", 60));
        source.rows.put(2L, call(2, "22222", 10));
        source.rows.put(3L, call(3, "33333", 60, 1003, APP));
        DurableDeliveryTest.Store receipts = new DurableDeliveryTest.Store();
        RoutedSink sink =
                new RoutedSink() {
                    @Override
                    public long insert(long calendar, CallEvent event) {
                        CallRecord original =
                                source.rows.values().stream()
                                        .filter(row ->
                                                CallEvent.from(row, "UTC")
                                                        .marker
                                                        .equals(event.marker))
                                        .findFirst()
                                        .orElseThrow();
                        DurableDelivery.Intent intent = receipts.get(original.key(), calendar);
                        assertEquals(DurableDelivery.State.IN_FLIGHT, intent.state);
                        assertEquals("automatic/" + calendar, intent.operation.owner);
                        assertEquals(event.fingerprint(), intent.payload.fingerprint());
                        assertEquals(original.start, event.start);
                        assertEquals(original.seconds * 1000, event.end - event.start);
                        if (calendar == 7) {
                            assertHidden(event, original.number);
                        } else if (calendar == 8) {
                            assertTrue(event.title.contains(NAME));
                            assertFalse(event.title.contains(original.number));
                            assertFalse(event.description.contains(original.number));
                        } else {
                            assertEquals(9, calendar);
                            assertTrue(event.title.contains(NAME));
                            assertTrue(event.description.contains(original.number));
                        }
                        return super.insert(calendar, event);
                    }
                };
        ActivationControl control = new ActivationControl(new ActivationControlTest.Store());
        ActivationControl.Settings settings =
                control.activate(
                        Map.of(
                                7L, Set.of(CallRecord.PHONE),
                                8L, Set.of(CallRecord.PHONE),
                                9L, Set.of(CallRecord.PHONE, APP)),
                        "UTC",
                        1000,
                        true,
                        false,
                        false,
                        Map.of(),
                        Map.of(
                                7L, rules(CallerDetails.NONE, 0, Set.of("11111")),
                                8L, rules(CallerDetails.NAME_ONLY, 30, Set.of())));
        DurableDelivery delivery = new DurableDelivery(receipts, sink);
        AutomaticDeliveryTest.Progress privateProgress = new AutomaticDeliveryTest.Progress();
        AutomaticDeliveryTest.Progress namedProgress = new AutomaticDeliveryTest.Progress();
        AutomaticDeliveryTest.Progress fullProgress = new AutomaticDeliveryTest.Progress();
        AutomaticDelivery privateRoute =
                new AutomaticDelivery(control, source, privateProgress, delivery);

        ScanDelivery.Batch first = privateRoute.runForCalendar(settings, 7, 1, () -> true);
        assertEquals(1, first.excluded);
        assertEquals(0, first.delivered);
        assertFalse(first.complete);
        assertEquals(1, privateProgress.value.lastId);
        assertNull(namedProgress.value);
        assertNull(fullProgress.value);
        assertNull(receipts.get(source.at(1).key(), 7));

        ScanDelivery.Batch named =
                new AutomaticDelivery(control, source, namedProgress, delivery)
                        .runForCalendar(settings, 8, 3, () -> true);
        assertTrue(named.complete);
        assertEquals(1, named.delivered);
        assertEquals(2, named.excluded);
        assertEquals(3, namedProgress.value.lastId);
        assertEquals(1, privateProgress.value.lastId);
        ScanDelivery.Batch full =
                new AutomaticDelivery(control, source, fullProgress, delivery)
                        .runForCalendar(settings, 9, 3, () -> true);
        assertTrue(full.complete);
        assertEquals(3, full.delivered);
        assertEquals(0, full.excluded);
        assertEquals(3, fullProgress.value.lastId);

        ScanDelivery.Batch remaining = privateRoute.runForCalendar(settings, 7, 3, () -> true);
        assertTrue(remaining.complete);
        assertEquals(1, remaining.delivered);
        assertEquals(1, remaining.excluded);
        assertEquals(3, privateProgress.value.lastId);
        assertEquals(5, sink.inserts);
        assertNull(receipts.get(source.at(2).key(), 8));
        assertNull(receipts.get(source.at(3).key(), 7));
        for (DurableDelivery.Intent receipt : receipts.rows.values()) {
            assertEquals(DurableDelivery.State.CONFIRMED, receipt.state);
            assertNull(receipt.payload);
        }
        assertEquals(0, privateRoute.runForCalendar(settings, 7, 3, () -> true).delivered);
        assertEquals(5, sink.inserts);
    }

    @Test
    public void postInsertAndKnownIdRecoveryKeepOriginalRedactionWhileAnotherRouteProgresses() {
        for (boolean crashAfterInsert : new boolean[] {true, false}) {
            CallRecord call = call(1, "12345", 60);
            DurableDeliveryTest.Store receipts = new DurableDeliveryTest.Store();
            if (!crashAfterInsert) receipts.crashAfter = DurableDelivery.State.ATTEMPTED;
            RoutedSink sink =
                    new RoutedSink() {
                        boolean crash = crashAfterInsert;

                        @Override
                        public long insert(long calendar, CallEvent event) {
                            long id = super.insert(calendar, event);
                            if (calendar == 7 && crash) {
                                crash = false;
                                throw new DurableDeliveryTest.Crash();
                            }
                            return id;
                        }

                        @Override
                        public List<SliceEngine.StoredEvent> find(long calendar, String marker) {
                            if (calendar == 7 && !crashAfterInsert) {
                                throw new AssertionError("Known event ID must be read directly");
                            }
                            return super.find(calendar, marker);
                        }
                    };
            DurableDelivery.Operation owner = operation(7, 1);
            DurableDelivery delivery = new DurableDelivery(receipts, sink);
            assertThrows(
                    DurableDeliveryTest.Crash.class,
                    () -> delivery.deliver(call, 7, "UTC", owner, () -> true, CallerDetails.NONE));
            DurableDelivery.Intent pending = receipts.get(call.key(), 7);
            assertEquals(
                    crashAfterInsert
                            ? DurableDelivery.State.IN_FLIGHT
                            : DurableDelivery.State.ATTEMPTED,
                    pending.state);
            String original = pending.fingerprint;
            assertHidden(pending.payload, call.number);
            assertEquals(1, sink.inserts);

            assertEquals(
                    DurableDelivery.Result.SAVED,
                    delivery.deliver(
                            call, 9, "UTC", operation(9, 1), () -> true, CallerDetails.FULL));
            assertSame(pending, receipts.get(call.key(), 7));
            assertTrue(sink.rows.get(2L).event.description.contains(call.number));
            DurableDelivery restarted = new DurableDelivery(receipts, sink);
            assertEquals(
                    crashAfterInsert
                            ? DurableDelivery.Result.RECOVERED
                            : DurableDelivery.Result.ALREADY_LOGGED,
                    restarted.deliver(
                            call, 7, "Australia/Brisbane", owner, () -> true, CallerDetails.FULL));
            assertEquals(original, sink.rows.get(1L).event.fingerprint());
            assertHidden(sink.rows.get(1L).event, call.number);
            assertEquals(DurableDelivery.State.CONFIRMED, receipts.get(call.key(), 7).state);
            assertNull(receipts.get(call.key(), 7).payload);
            assertEquals(DurableDelivery.State.CONFIRMED, receipts.get(call.key(), 9).state);
            assertEquals(2, sink.inserts);
            assertEquals(2, sink.rows.size());
        }
    }

    @Test
    public void everyPendingBoundaryRejectsNewGenerationAndOtherDestinationOwnership() {
        for (DurableDelivery.State boundary :
                List.of(
                        DurableDelivery.State.READY,
                        DurableDelivery.State.IN_FLIGHT,
                        DurableDelivery.State.ATTEMPTED)) {
            CallRecord call = call(1, "12345", 60);
            DurableDeliveryTest.Store receipts = new DurableDeliveryTest.Store();
            receipts.crashAfter = boundary;
            RoutedSink sink = new RoutedSink();
            DurableDelivery delivery = new DurableDelivery(receipts, sink);
            assertThrows(
                    DurableDeliveryTest.Crash.class,
                    () ->
                            delivery.deliver(
                                    call,
                                    7,
                                    "UTC",
                                    operation(7, 1),
                                    () -> true,
                                    CallerDetails.NONE));
            DurableDelivery.Intent original = receipts.get(call.key(), 7);
            assertEquals(boundary, original.state);
            assertHidden(original.payload, call.number);
            int inserts = sink.inserts;
            for (DurableDelivery.Operation rejected : List.of(operation(7, 2), operation(9, 1))) {
                assertEquals(
                        DurableDelivery.Result.PAUSED,
                        delivery.deliver(call, 7, "UTC", rejected, () -> true, CallerDetails.FULL));
                assertEquals(
                        DurableDelivery.Result.PAUSED,
                        delivery.resume(call.key(), 7, rejected, () -> true));
                assertSame(original, receipts.get(call.key(), 7));
                assertEquals(inserts, sink.inserts);
            }
            assertEquals(boundary == DurableDelivery.State.ATTEMPTED ? 1 : 0, sink.inserts);
        }
    }

    @Test
    public void ambiguousMarkersAndWrongCalendarReadbackNeverConfirmOrDuplicate() {
        for (boolean ambiguousMarker : new boolean[] {true, false}) {
            CallRecord call = call(1, "12345", 60);
            DurableDeliveryTest.Store receipts = new DurableDeliveryTest.Store();
            if (!ambiguousMarker) receipts.crashAfter = DurableDelivery.State.ATTEMPTED;
            RoutedSink sink =
                    new RoutedSink() {
                        boolean crash = ambiguousMarker;

                        @Override
                        public long insert(long calendar, CallEvent event) {
                            long id = super.insert(calendar, event);
                            if (calendar == 7 && crash) {
                                crash = false;
                                throw new DurableDeliveryTest.Crash();
                            }
                            return id;
                        }

                        @Override
                        public List<SliceEngine.StoredEvent> find(long calendar, String marker) {
                            List<SliceEngine.StoredEvent> found = super.find(calendar, marker);
                            if (calendar == 7 && ambiguousMarker) {
                                assertEquals(1, found.size());
                                return List.of(
                                        found.get(0),
                                        new SliceEngine.StoredEvent(
                                                999, calendar, found.get(0).event));
                            }
                            return found;
                        }

                        @Override
                        public SliceEngine.StoredEvent read(long id) {
                            SliceEngine.StoredEvent stored = super.read(id);
                            if (!ambiguousMarker && stored != null && stored.calendar == 7) {
                                return new SliceEngine.StoredEvent(stored.id, 9, stored.event);
                            }
                            return stored;
                        }
                    };
            DurableDelivery delivery = new DurableDelivery(receipts, sink);
            assertThrows(
                    DurableDeliveryTest.Crash.class,
                    () ->
                            delivery.deliver(
                                    call,
                                    7,
                                    "UTC",
                                    operation(7, 1),
                                    () -> true,
                                    CallerDetails.NONE));
            assertEquals(
                    DurableDelivery.Result.SAVED,
                    delivery.deliver(
                            call, 9, "UTC", operation(9, 1), () -> true, CallerDetails.FULL));
            assertEquals(
                    DurableDelivery.Result.REVIEW_REQUIRED,
                    new DurableDelivery(receipts, sink)
                            .resume(call.key(), 7, operation(7, 1), () -> true));
            assertEquals(DurableDelivery.State.REVIEW, receipts.get(call.key(), 7).state);
            assertNull(receipts.get(call.key(), 7).payload);
            assertEquals(
                    DurableDelivery.Result.REVIEW_REQUIRED,
                    delivery.deliver(
                            call, 7, "UTC", operation(7, 2), () -> true, CallerDetails.FULL));
            assertEquals(DurableDelivery.State.CONFIRMED, receipts.get(call.key(), 9).state);
            assertHidden(sink.rows.get(1L).event, call.number);
            assertEquals(2, sink.inserts);
            assertEquals(2, sink.rows.size());
        }
    }

    @Test
    public void laterPolicyPreservesEachDestinationsHumanEditDeletionAndUnchangedEvent() {
        CallRecord call = call(1, "12345", 60);
        DurableDeliveryTest.Store receipts = new DurableDeliveryTest.Store();
        RoutedSink sink = new RoutedSink();
        DurableDelivery delivery = new DurableDelivery(receipts, sink);
        assertEquals(
                DurableDelivery.Result.SAVED,
                delivery.deliver(call, 7, "UTC", operation(7, 1), () -> true, CallerDetails.NONE));
        assertEquals(
                DurableDelivery.Result.SAVED,
                delivery.deliver(
                        call, 8, "UTC", operation(8, 1), () -> true, CallerDetails.NAME_ONLY));
        assertEquals(
                DurableDelivery.Result.SAVED,
                delivery.deliver(call, 9, "UTC", operation(9, 1), () -> true, CallerDetails.FULL));
        CallEvent original = sink.rows.get(1L).event;
        CallEvent edit =
                new CallEvent(
                        "Human edit",
                        original.description,
                        original.start,
                        original.end,
                        original.timezone,
                        original.marker);
        sink.rows.put(1L, new SliceEngine.StoredEvent(1, 7, edit));
        sink.rows.remove(2L);
        String unchanged = sink.rows.get(3L).event.fingerprint();

        for (long calendar : List.of(7L, 8L)) {
            assertEquals(
                    DurableDelivery.Result.REVIEW_REQUIRED,
                    delivery.deliver(
                            call,
                            calendar,
                            "UTC",
                            operation(calendar, 2),
                            () -> true,
                            CallerDetails.FULL));
            assertEquals(DurableDelivery.State.REVIEW, receipts.get(call.key(), calendar).state);
        }
        assertEquals(
                DurableDelivery.Result.ALREADY_LOGGED,
                delivery.deliver(call, 9, "UTC", operation(9, 2), () -> true, CallerDetails.NONE));
        assertSame(edit, sink.rows.get(1L).event);
        assertFalse(sink.rows.containsKey(2L));
        assertEquals(unchanged, sink.rows.get(3L).event.fingerprint());
        assertEquals(3, sink.inserts);
        assertEquals(2, sink.rows.size());
    }

    @Test
    public void pausedAndStaleWorkersCannotWidenPendingRulesOrReplayPriorHistory() {
        ActivationControlTest.Store settingsStore = new ActivationControlTest.Store();
        ActivationControl control = new ActivationControl(settingsStore);
        Map<Long, Set<String>> routes =
                Map.of(7L, Set.of(CallRecord.PHONE), 9L, Set.of(CallRecord.PHONE));
        ActivationControl.Settings old =
                control.activate(
                        routes,
                        "UTC",
                        1000,
                        true,
                        true,
                        true,
                        Map.of(),
                        Map.of(7L, rules(CallerDetails.NONE, 0, Set.of())));
        CallRecord before = call(1, "12345", 60);
        PagedCallsTest.Source source = new PagedCallsTest.Source();
        source.rows.put(1L, before);
        DurableDeliveryTest.Store receipts = new DurableDeliveryTest.Store();
        receipts.crashAfter = DurableDelivery.State.READY;
        RoutedSink sink = new RoutedSink();
        DurableDelivery delivery = new DurableDelivery(receipts, sink);
        assertThrows(
                DurableDeliveryTest.Crash.class,
                () ->
                        delivery.deliver(
                                before,
                                7,
                                "UTC",
                                old.operation(7),
                                () -> control.allowed(old),
                                CallerDetails.NONE));
        DurableDelivery.Intent pending = receipts.get(before.key(), 7);
        control.pause();
        ActivationControl restarted = new ActivationControl(settingsStore);
        AutomaticDeliveryTest.Progress progress = new AutomaticDeliveryTest.Progress();
        AutomaticDelivery runner = new AutomaticDelivery(restarted, source, progress, delivery);
        assertEquals(
                DurableDelivery.Result.PAUSED,
                runner.runForCalendar(old, 7, 4, () -> true).stopped);
        assertNull(progress.value);
        assertEquals(0, sink.inserts);

        ActivationControl.Settings current =
                restarted.activate(routes, "UTC", 2000, true, true, true);
        assertEquals(old.generation + 1, current.generation);
        assertEquals(
                DurableDelivery.Result.PAUSED,
                runner.runForCalendar(old, 7, 4, () -> true).stopped);
        source.rows.put(2L, call(2, "22222", 60, 2001, CallRecord.PHONE));
        ScanDelivery.Batch result = runner.runForCalendar(current, 7, 4, () -> true);
        assertTrue(result.complete);
        assertEquals(1, result.excluded);
        assertEquals(1, result.delivered);
        assertSame(pending, receipts.get(before.key(), 7));
        assertHidden(pending.payload, before.number);
        assertEquals(1, sink.inserts);
        assertTrue(sink.rows.get(1L).event.description.contains("22222"));
        assertEquals(current.generation, receipts.get(source.at(2).key(), 7).operation.generation);
        restarted.pause();
        source.rows.put(3L, call(3, "33333", 60, 2002, CallRecord.PHONE));
        assertEquals(
                DurableDelivery.Result.PAUSED,
                runner.runForCalendar(current, 7, 4, () -> true).stopped);
        assertEquals(2, progress.value.lastId);
        assertEquals(1, sink.inserts);
    }

    private static RouteRules rules(
            CallerDetails details, long minimumSeconds, Set<String> excluded) {
        return new RouteRules(RouteSchedule.ALL, details, minimumSeconds, false, excluded);
    }

    private static DurableDelivery.Operation operation(long calendar, long generation) {
        return new DurableDelivery.Operation("automatic/" + calendar, generation);
    }

    private static CallRecord call(long id, String number, long seconds) {
        return call(id, number, seconds, 1000 + id, CallRecord.PHONE);
    }

    private static CallRecord call(
            long id, String number, long seconds, long start, String source) {
        return new CallRecord(
                "fixture",
                Long.toString(id),
                start,
                seconds,
                1,
                NAME,
                number,
                Integer.valueOf(1),
                null,
                source);
    }

    private static void assertHidden(CallEvent event, String number) {
        assertFalse(event.title.contains(NAME));
        assertFalse(event.title.contains(number));
        assertFalse(event.description.contains(NAME));
        assertFalse(event.description.contains(number));
    }

    private static class RoutedSink implements SliceEngine.CalendarSink {
        final Map<Long, SliceEngine.StoredEvent> rows = new LinkedHashMap<>();
        int inserts;

        @Override
        public boolean writable(long calendar) {
            return calendar == 7 || calendar == 8 || calendar == 9;
        }

        @Override
        public long insert(long calendar, CallEvent event) {
            long id = ++inserts;
            rows.put(id, new SliceEngine.StoredEvent(id, calendar, event));
            return id;
        }

        @Override
        public List<SliceEngine.StoredEvent> find(long calendar, String marker) {
            List<SliceEngine.StoredEvent> found = new ArrayList<>();
            for (SliceEngine.StoredEvent stored : rows.values()) {
                if (stored.calendar == calendar && marker.equals(stored.event.marker))
                    found.add(stored);
            }
            return found;
        }

        @Override
        public SliceEngine.StoredEvent read(long id) {
            return rows.get(id);
        }
    }
}
