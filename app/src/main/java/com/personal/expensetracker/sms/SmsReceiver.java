package com.personal.expensetracker.sms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.util.Log;

import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.SmsCandidateEntity;
import com.personal.expensetracker.security.SmsPreferences;
import com.personal.expensetracker.util.SmsParser;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SmsReceiver extends BroadcastReceiver {
    private static final String TAG = "SmsReceiver";
    private static final int MAX_MESSAGE_LENGTH = 8192;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())
                || !SmsPreferences.isEnabled(context)) {
            return;
        }

        SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0 || messages[0] == null) {
            return;
        }

        String sender = messages[0].getOriginatingAddress();
        long receivedAt = messages[0].getTimestampMillis();
        StringBuilder body = new StringBuilder();
        for (SmsMessage message : messages) {
            if (message == null || message.getMessageBody() == null) {
                continue;
            }
            String part = message.getMessageBody();
            if (body.length() + part.length() > MAX_MESSAGE_LENGTH) {
                return;
            }
            body.append(part);
            receivedAt = Math.max(receivedAt, message.getTimestampMillis());
        }
        String messageBody = body.toString();
        if (messageBody.isEmpty() || sender == null || sender.trim().isEmpty()) {
            return;
        }

        final long messageReceivedAt = receivedAt;
        PendingResult pendingResult = goAsync();
        Context applicationContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(applicationContext);
                database.getOpenHelper().getWritableDatabase();
                if (!database.smsDao().isSenderAllowed(SmsParser.normalizeSender(sender))) {
                    return;
                }

                SmsParser.ParsedMessage parsed = SmsParser.parse(
                        sender,
                        messageBody,
                        messageReceivedAt);
                if (parsed == null) {
                    return;
                }
                SmsCandidateEntity candidate = new SmsCandidateEntity(
                        parsed.sender,
                        parsed.amountPesewas,
                        parsed.suggestedType,
                        parsed.suggestedCategory,
                        parsed.receivedAt,
                        parsed.fingerprint);
                long candidateId = database.smsDao().insertCandidate(candidate);
                if (candidateId > 0) {
                    SmsNotificationHelper.show(applicationContext, candidateId, parsed);
                }
            } catch (GeneralSecurityException
                     | IOException
                     | android.database.SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Incoming SMS could not be processed.", exception);
            } finally {
                pendingResult.finish();
            }
        });
    }
}
