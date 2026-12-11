package com.personal.expensetracker.sms;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.personal.expensetracker.R;
import com.personal.expensetracker.ui.SmsReviewActivity;
import com.personal.expensetracker.util.Money;
import com.personal.expensetracker.util.SmsParser;

import java.text.DateFormat;
import java.util.Date;

public final class SmsNotificationHelper {
    private static final String TAG = "SmsNotifications";
    private static final String CHANNEL_ID = "recognized_transactions";
    private static final String CHANNEL_NAME = "Transaction message review";

    private SmsNotificationHelper() {
    }

    public static void show(
            Context context,
            long candidateId,
            SmsParser.ParsedMessage message) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        createChannel(context);
        String category = message.suggestedCategory == null
                ? context.getString(R.string.sms_category_unknown)
                : message.suggestedCategory;
        String type = displayType(context, message.suggestedType);
        String receivedAt = DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM,
                DateFormat.SHORT).format(new Date(message.receivedAt));
        String details = context.getString(
                R.string.sms_notification_details,
                message.sender,
                type,
                Money.formatCedis(message.amountPesewas),
                category,
                receivedAt);

        Intent reviewIntent = new Intent(context, SmsReviewActivity.class);
        reviewIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                notificationId(candidateId),
                reviewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification publicNotification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(context.getString(R.string.sms_notification_private_title))
                .setContentText(context.getString(R.string.sms_notification_private_text))
                .build();
        Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(context.getString(
                        R.string.sms_notification_title,
                        message.sender))
                .setContentText(context.getString(
                        R.string.sms_notification_summary,
                        Money.formatCedis(message.amountPesewas),
                        type))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(details))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicNotification)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build();

        try {
            NotificationManagerCompat.from(context).notify(
                    notificationId(candidateId),
                    notification);
        } catch (SecurityException exception) {
            Log.w(TAG, "Notification permission is not available.", exception);
        }
    }

    private static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        manager.createNotificationChannel(channel);
    }

    private static int notificationId(long candidateId) {
        int id = (int) (candidateId % Integer.MAX_VALUE);
        return id == 0 ? 1 : id;
    }

    private static String displayType(Context context, String type) {
        if ("TRANSFER".equals(type)) {
            return context.getString(R.string.transaction_type_transfer);
        }
        if ("INCOME".equals(type)) {
            return context.getString(R.string.transaction_type_income);
        }
        if ("EXPENSE".equals(type)) {
            return context.getString(R.string.transaction_type_expense);
        }
        return TextUtils.isEmpty(type)
                ? context.getString(R.string.sms_type_unknown)
                : type;
    }
}
