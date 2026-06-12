package com.example.alarm.services;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.example.alarm.R;
import com.example.alarm.utils.TimeUtils;
import com.example.alarm.view.activities.MainActivity;

import java.util.List;

public class TimerService extends Service {

    public static final String ACTION_START_TIMER = "START_TIMER";
    public static final String ACTION_PAUSE_TIMER = "PAUSE_TIMER";
    public static final String ACTION_STOP_TIMER = "STOP_TIMER";
    public static final String ACTION_DISMISS_ALARM = "DISMISS_ALARM"; // Thêm action mới
    public static final String EXTRA_DELAY_MILLIS = "delay_millis";
    public static final String TIMER_FINISHED_ACTION = "com.example.alarm.TIMER_FINISHED";
    public static final String TIMER_TICK_ACTION = "com.example.alarm.TIMER_TICK";
    public static final String TIMER_DISMISSED_ACTION = "com.example.alarm.TIMER_DISMISSED"; // Thêm broadcast mới
    public static final String EXTRA_REMAINING_MILLIS = "remaining_millis";

    private static final int ONGOING_NOTIFICATION_ID = 1;
    private static final int FINISHED_NOTIFICATION_ID = 999;
    private static final String CHANNEL_ID = "TimerChannel";
    private static final String FINISHED_CHANNEL_ID = "TimerFinishedChannel";
    private static final String TAG = "TimerService";

    private CountDownTimer countDownTimer;
    private NotificationManager notificationManager;
    private AudioManager audioManager;
    private Vibrator vibrator;
    private Handler handler;
    private long totalMillis = 0;
    private boolean hasTimerFinished = false;
    private Ringtone alarmRingtone;

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        handler = new Handler(Looper.getMainLooper());
        createNotificationChannels();
        Log.d(TAG, "TimerService created");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand called with action: " + (intent != null ? intent.getAction() : "null"));
        if (intent != null) {
            String action = intent.getAction();

            if (ACTION_START_TIMER.equals(action)) {
                long delayMillis = intent.getLongExtra(EXTRA_DELAY_MILLIS, 0);
                Log.d(TAG, "Starting timer with " + delayMillis + " ms");
                startTimer(delayMillis);
            } else if (ACTION_PAUSE_TIMER.equals(action)) {
                Log.d(TAG, "Pausing timer");
                pauseTimer();
            } else if (ACTION_STOP_TIMER.equals(action)) {
                Log.d(TAG, "Stopping timer");
                stopTimer();
            } else if (ACTION_DISMISS_ALARM.equals(action)) {
                Log.d(TAG, "Dismissing alarm");
                dismissAlarm();
            }
        }

        return START_STICKY;
    }

    private void startTimer(long millis) {
        totalMillis = millis;
        hasTimerFinished = false;

        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        countDownTimer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                updateOngoingNotification(millisUntilFinished);
                Intent tickIntent = new Intent(TIMER_TICK_ACTION);
                tickIntent.putExtra(EXTRA_REMAINING_MILLIS, millisUntilFinished);
                sendBroadcast(tickIntent);
                Log.d(TAG, "Timer tick: " + millisUntilFinished + " ms remaining");
            }

            @Override
            public void onFinish() {
                Log.d(TAG, "Timer finished");
                onTimerFinished();
            }
        };

        countDownTimer.start();

        Notification notification = createOngoingNotification(millis);
        if (notification != null) {
            startForeground(ONGOING_NOTIFICATION_ID, notification);
            Log.d(TAG, "Foreground service started with ongoing notification");
        } else {
            Log.e(TAG, "Notification is null, cannot start foreground");
            stopSelf();
        }
    }

    private void pauseTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        stopForeground(true);
        hasTimerFinished = false;
        Log.d(TAG, "Timer paused, foreground stopped");
    }

    private void stopTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        stopAlarmSoundAndVibration();
        stopForeground(true);
        notificationManager.cancel(FINISHED_NOTIFICATION_ID);
        hasTimerFinished = false;
        stopSelf();
        Log.d(TAG, "Timer stopped, service stopped");
    }

    // Thêm phương thức mới để xử lý việc tắt chuông
    private void dismissAlarm() {
        Log.d(TAG, "Dismissing alarm - stopping sound and vibration");
        stopAlarmSoundAndVibration();
        notificationManager.cancel(FINISHED_NOTIFICATION_ID);

        // Gửi broadcast để thông báo timer đã được dismiss
        Intent broadcast = new Intent(TIMER_DISMISSED_ACTION);
        sendBroadcast(broadcast);

        hasTimerFinished = false;
        stopSelf();
    }

    // Thêm phương thức để dừng âm thanh và rung
    private void stopAlarmSoundAndVibration() {
        try {
            if (alarmRingtone != null && alarmRingtone.isPlaying()) {
                alarmRingtone.stop();
                alarmRingtone = null;
                Log.d(TAG, "Alarm sound stopped");
            }

            if (vibrator != null) {
                vibrator.cancel();
                Log.d(TAG, "Vibration stopped");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error stopping alarm sound or vibration", e);
        }
    }

    private void onTimerFinished() {
        if (hasTimerFinished) {
            Log.d(TAG, "Timer already finished, ignoring duplicate call");
            return;
        }

        hasTimerFinished = true;

        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        stopForeground(true);

        boolean isAppInForeground = isAppInForeground();
        Log.d(TAG, "App is in foreground: " + isAppInForeground);

        if (!isAppInForeground) {
            playAlarmSoundAndVibration();
            showFinishedNotification();
            Log.d(TAG, "Timer finished - app in background: played sound and showed notification");
        } else {
            Log.d(TAG, "Timer finished - app in foreground: skipped sound and notification, UI will handle it");
        }

        Intent broadcast = new Intent(TIMER_FINISHED_ACTION);
        sendBroadcast(broadcast);

        // Tăng thời gian tự động tắt lên 5 phút để người dùng có thời gian phản ứng
        handler.postDelayed(() -> {
            if (hasTimerFinished) {
                stopAlarmSoundAndVibration();
                stopSelf();
            }
        }, 300000);
    }

    private void playAlarmSoundAndVibration() {
        try {
            // không fallback sang TYPE_NOTIFICATION
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) {
                Log.e(TAG, "No default alarm sound available, cannot play sound");
                return; // Không phát âm thanh nếu TYPE_ALARM không có
            }

            if (audioManager != null) {
                int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);

                if (currentVolume < maxVolume / 2) {
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0);
                }

                alarmRingtone = RingtoneManager.getRingtone(this, alarmUri);
                if (alarmRingtone != null) {
                    alarmRingtone.setStreamType(AudioManager.STREAM_ALARM);
                    alarmRingtone.setLooping(true); // Thêm loop để chuông kêu liên tục
                    alarmRingtone.play();
                    Log.d(TAG, "Playing alarm sound: " + alarmUri);
                } else {
                    Log.e(TAG, "Failed to initialize Ringtone for alarm URI: " + alarmUri);
                }
            }

            if (vibrator != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    long[] pattern = {0, 1000, 500, 1000, 500, 2000};
                    VibrationEffect effect = VibrationEffect.createWaveform(pattern, 0); // Repeat pattern
                    vibrator.vibrate(effect);
                } else {
                    long[] pattern = {0, 1000, 500, 1000, 500, 2000};
                    vibrator.vibrate(pattern, 0); // Repeat pattern
                }
                Log.d(TAG, "Vibration started");
            }

        } catch (Exception e) {
            Log.e(TAG, "Error playing alarm sound or vibration", e);
        }
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ongoingChannel = new NotificationChannel(
                    CHANNEL_ID,
                    "Timer Ongoing",
                    NotificationManager.IMPORTANCE_LOW
            );
            ongoingChannel.setDescription("Hiển thị thời gian đếm ngược");
            ongoingChannel.setSound(null, null);
            ongoingChannel.enableVibration(false);
            ongoingChannel.setShowBadge(false);
            ongoingChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            notificationManager.createNotificationChannel(ongoingChannel);
            Log.d(TAG, "Created ongoing notification channel");

            NotificationChannel finishedChannel = new NotificationChannel(
                    FINISHED_CHANNEL_ID,
                    "Timer Finished",
                    NotificationManager.IMPORTANCE_HIGH
            );
            finishedChannel.setDescription("Thông báo khi hẹn giờ hoàn thành");

            // Chỉ sử dụng TYPE_ALARM, không fallback sang TYPE_NOTIFICATION
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) {
                Log.e(TAG, "No default alarm sound available for notification channel");
                // Không setSound nếu TYPE_ALARM không có
            } else {
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                        .build();
                finishedChannel.setSound(alarmUri, audioAttributes);
            }

            finishedChannel.enableVibration(true);
            finishedChannel.setVibrationPattern(new long[]{0, 1000, 500, 1000, 500, 2000});
            finishedChannel.setShowBadge(true);
            finishedChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            finishedChannel.setBypassDnd(true);

            notificationManager.createNotificationChannel(finishedChannel);
            Log.d(TAG, "Created finished notification channel with alarm sound: " + alarmUri);
        }
    }

    private Notification createOngoingNotification(long remainingMillis) {
        String timeText = TimeUtils.formatMillisToMinutesSeconds(remainingMillis);

        Intent openAppIntent = new Intent(this, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent pauseIntent = new Intent(this, TimerService.class);
        pauseIntent.setAction(ACTION_PAUSE_TIMER);
        PendingIntent pausePendingIntent = PendingIntent.getService(
                this,
                1,
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, TimerService.class);
        stopIntent.setAction(ACTION_STOP_TIMER);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this,
                2,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle("Bộ đếm ngược đang chạy")
                .setContentText("Thời gian còn lại: " + timeText)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(R.drawable.ic_pause, "Tạm dừng", pausePendingIntent)
                .addAction(R.drawable.ic_stop, "Dừng", stopPendingIntent)
                .setProgress(100, calculateProgress(remainingMillis), false);

        return builder.build();
    }

    private void updateOngoingNotification(long remainingMillis) {
        Notification notification = createOngoingNotification(remainingMillis);
        notificationManager.notify(ONGOING_NOTIFICATION_ID, notification);
    }

    private void showFinishedNotification() {
        Intent openAppIntent = new Intent(this, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                3,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Thêm PendingIntent cho nút Hủy
        Intent dismissIntent = new Intent(this, TimerService.class);
        dismissIntent.setAction(ACTION_DISMISS_ALARM);
        PendingIntent dismissPendingIntent = PendingIntent.getService(
                this,
                4, // ID khác để tránh conflict
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Chỉ sử dụng TYPE_ALARM, không fallback sang TYPE_NOTIFICATION
        Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        long[] vibrationPattern = {0, 1000, 500, 1000, 500, 2000};

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, FINISHED_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle("HẸN GIỜ ĐÃ KẾT THÚC!")
                .setContentText("Bộ đếm ngược của bạn đã hoàn thành!")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Bộ đếm ngược của bạn đã hoàn thành!\nNhấn Hủy để tắt chuông."))
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setVibrate(vibrationPattern)
                .setAutoCancel(false) // Không tự động cancel khi nhấn vào
                .setOngoing(true) // Làm cho notification khó bị dismiss
                .setFullScreenIntent(pendingIntent, true)
                .addAction(R.drawable.ic_stop, "Hủy", dismissPendingIntent) // Thêm nút Hủy
                .setProgress(0, 0, false);

        if (alarmUri != null) {
            builder.setSound(alarmUri);
        } else {
            Log.e(TAG, "No default alarm sound available for notification");
        }

        try {
            notificationManager.notify(FINISHED_NOTIFICATION_ID, builder.build());
            Log.d(TAG, "Finished notification shown with dismiss button, ID: " + FINISHED_NOTIFICATION_ID);
        } catch (Exception e) {
            Log.e(TAG, "Error showing finished notification", e);
        }
    }

    private int calculateProgress(long remainingMillis) {
        if (totalMillis <= 0) return 0;
        return (int) (((double) (totalMillis - remainingMillis) / totalMillis) * 100);
    }

    private boolean isAppInForeground() {
        try {
            ActivityManager activityManager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (activityManager == null) return false;

            List<ActivityManager.RunningAppProcessInfo> appProcesses = activityManager.getRunningAppProcesses();
            if (appProcesses == null) return false;

            String packageName = getPackageName();
            for (ActivityManager.RunningAppProcessInfo appProcess : appProcesses) {
                if (packageName.equals(appProcess.processName)) {
                    boolean isForeground = appProcess.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
                    Log.d(TAG, "App process found, importance: " + appProcess.importance + ", isForeground: " + isForeground);
                    return isForeground;
                }
            }

            Log.d(TAG, "App process not found in running processes");
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error checking if app is in foreground", e);
            return false;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
        stopAlarmSoundAndVibration(); // Đảm bảo tắt âm thanh khi destroy
        notificationManager.cancel(FINISHED_NOTIFICATION_ID);
        notificationManager.cancel(ONGOING_NOTIFICATION_ID);
        hasTimerFinished = false;
        Log.d(TAG, "TimerService destroyed");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}