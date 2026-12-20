// SPDX-License-Identifier: Apache-2.0
package org.calltrack.qualification.voip;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.OutcomeReceiver;
import android.telecom.CallAttributes;
import android.telecom.CallControl;
import android.telecom.CallControlCallback;
import android.telecom.CallEndpoint;
import android.telecom.CallEventCallback;
import android.telecom.CallException;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Emulator-only peer. No remote endpoint, dialling, audio, history or calendar access. */
public final class Fixture extends Instrumentation implements CallControlCallback, CallEventCallback {
    private static final Executor DIRECT = Runnable::run;
    private String token;
    private String stage = "preflight";

    /** Advertise callback eligibility. Never act on returned calls. */
    public static final class Callback extends Activity {
        @Override protected void onCreate(Bundle state) {
            super.onCreate(state);
            finish();
        }
    }

    @Override public void onCreate(Bundle args) {
        token = args.getString("fixtureToken", "");
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            if (!Build.HARDWARE.equals("ranchu") || Build.VERSION.SDK_INT != 37
                    || !token.matches("[0-9a-f]{32}")) throw new IllegalStateException();
            TelecomManager telecom = getTargetContext().getSystemService(TelecomManager.class);
            if (!telecom.getOwnSelfManagedPhoneAccounts().isEmpty()) throw new IllegalStateException();
            PhoneAccountHandle handle = new PhoneAccountHandle(
                    new ComponentName(getTargetContext(), Callback.class), token);
            PhoneAccount account = PhoneAccount.builder(handle, "Synthetic account")
                    .setCapabilities(PhoneAccount.CAPABILITY_SUPPORTS_TRANSACTIONAL_OPERATIONS)
                    .addSupportedUriScheme(PhoneAccount.SCHEME_SIP)
                    .build();
            stage = "register";
            telecom.registerPhoneAccount(account);
            try {
                if (telecom.getOwnSelfManagedPhoneAccounts().size() != 1)
                    throw new IllegalStateException();
                result.putString("first", exercise(telecom, handle, false));
                result.putString("excluded", exercise(telecom, handle, true));
                result.putString("last", exercise(telecom, handle, false));
            } finally {
                telecom.unregisterPhoneAccount(handle);
            }
            stage = "unregister";
            if (!telecom.getOwnSelfManagedPhoneAccounts().isEmpty()) throw new IllegalStateException();
            finish(Activity.RESULT_OK, result);
        } catch (Exception failure) {
            Bundle error = new Bundle();
            error.putString("failure", stage + " " + failure.getClass().getSimpleName());
            if (failure.getCause() instanceof CallException call) error.putInt("code", call.getCode());
            finish(Activity.RESULT_CANCELED, error);
        }
    }

    private String exercise(TelecomManager telecom, PhoneAccountHandle handle, boolean excluded)
            throws Exception {
        stage = "add";
        CallAttributes attributes = new CallAttributes.Builder(
                handle, CallAttributes.DIRECTION_INCOMING, "Synthetic caller",
                Uri.parse("sip:fixture@example.invalid"))
                .setLogExcluded(excluded).build();
        if (attributes.isLogExcluded() != excluded) throw new IllegalStateException();
        Result<CallControl> added = new Result<>();
        telecom.addCall(attributes, DIRECT, added, this, this);
        CallControl call = added.await();
        try {
            stage = "answer";
            Result<Void> answered = new Result<>();
            call.answer(CallAttributes.AUDIO_CALL, DIRECT, answered);
            answered.await();
            Thread.sleep(1400);
        } finally {
            Result<Void> ended = new Result<>();
            call.disconnect(new DisconnectCause(DisconnectCause.LOCAL), DIRECT, ended);
            ended.await();
        }
        stage = "id";
        Thread.sleep(700);
        byte[] key = (token + call.getCallId()).getBytes(StandardCharsets.UTF_8);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key));
    }

    private static final class Result<T> implements OutcomeReceiver<T, CallException> {
        private final CompletableFuture<T> value = new CompletableFuture<>();
        @Override public void onResult(T result) { value.complete(result); }
        @Override public void onError(CallException error) { value.completeExceptionally(error); }
        T await() throws Exception { return value.get(8, TimeUnit.SECONDS); }
    }

    @Override public void onAnswer(int type, Consumer<Boolean> reply) { reply.accept(false); }
    @Override public void onCallStreamingStarted(Consumer<Boolean> reply) { reply.accept(false); }
    @Override public void onDisconnect(DisconnectCause cause, Consumer<Boolean> reply) { reply.accept(true); }
    @Override public void onSetActive(Consumer<Boolean> reply) { reply.accept(true); }
    @Override public void onSetInactive(Consumer<Boolean> reply) { reply.accept(true); }
    @Override public void onAvailableCallEndpointsChanged(List<CallEndpoint> endpoints) {}
    @Override public void onCallEndpointChanged(CallEndpoint endpoint) {}
    @Override public void onCallStreamingFailed(int reason) {}
    @Override public void onEvent(String event, Bundle extras) {}
    @Override public void onMuteStateChanged(boolean muted) {}
}
