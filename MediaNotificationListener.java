package com.minimal.carlauncher;

import android.annotation.TargetApi;
import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.List;

@TargetApi(Build.VERSION_CODES.LOLLIPOP)
public class MediaNotificationListener extends NotificationListenerService {

    public interface TrackListener {
        void onTrackChanged(String title, String artist, boolean isPlaying);
    }

    private static TrackListener activeListener;
    private static String lastTitle = "";
    private static String lastArtist = "";
    private static boolean lastPlaying = false;

    public static void setTrackListener(TrackListener listener) {
        activeListener = listener;
        if (listener != null) {
            listener.onTrackChanged(lastTitle, lastArtist, lastPlaying);
        }
    }

    public static void queryActiveSession(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return;
        try {
            MediaSessionManager msm = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (msm == null) return;
            ComponentName cn = new ComponentName(context, MediaNotificationListener.class);
            List<MediaController> controllers = msm.getActiveSessions(cn);
            if (controllers != null && !controllers.isEmpty()) {
                updateFromController(controllers.get(0));
            }
        } catch (SecurityException ignored) {
            // El usuario aun no ha habilitado acceso a notificaciones (opcional)
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        queryActiveSession(this);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        queryActiveSession(this);
    }

    private static void updateFromController(MediaController controller) {
        if (controller == null) return;
        MediaMetadata meta = controller.getMetadata();
        PlaybackState state = controller.getPlaybackState();

        String title = "";
        String artist = "";
        if (meta != null) {
            CharSequence t = meta.getText(MediaMetadata.METADATA_KEY_TITLE);
            CharSequence a = meta.getText(MediaMetadata.METADATA_KEY_ARTIST);
            if (t != null) title = t.toString();
            if (a != null) artist = a.toString();
        }
        boolean playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;

        lastTitle = title;
        lastArtist = artist;
        lastPlaying = playing;

        if (activeListener != null) {
            activeListener.onTrackChanged(title, artist, playing);
        }
    }
}
