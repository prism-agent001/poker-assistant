package com.poker.assistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.WindowManager;
import android.view.View;
import android.widget.TextView;
import java.nio.ByteBuffer;
import java.util.List;

public class OverlayService extends Service {

    private MediaProjection mProjection;
    private VirtualDisplay mVirtualDisplay;
    private ImageReader mImageReader;
    private WindowManager mWindowManager;
    private View mOverlayView;
    private Handler mHandler;
    private int mWidth, mHeight, mDensity;

    private static final String CHANNEL_ID = "poker_assistant";

    @Override
    public void onCreate() {
        super.onCreate();
        mHandler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
        startForeground(1, buildNotification());
        setupOverlay();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        int resultCode = intent.getIntExtra("resultCode", -1);
        Intent data = intent.getParcelableExtra("data");

        MediaProjectionManager mgr = (MediaProjectionManager)
                getSystemService(MEDIA_PROJECTION_SERVICE);
        mProjection = mgr.getMediaProjection(resultCode, data);

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        mWidth = metrics.widthPixels;
        mHeight = metrics.heightPixels;
        mDensity = metrics.densityDpi;

        startCapture();
        return START_STICKY;
    }

    private void setupOverlay() {
        mWindowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        mOverlayView = LayoutInflater.from(this).inflate(R.layout.overlay, null);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = 10;
        params.y = 100;

        mWindowManager.addView(mOverlayView, params);
    }

    private void startCapture() {
        mImageReader = ImageReader.newInstance(mWidth, mHeight,
                PixelFormat.RGBA_8888, 2);

        mVirtualDisplay = mProjection.createVirtualDisplay("PokerCapture",
                mWidth, mHeight, mDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mImageReader.getSurface(), null, null);

        // Capture setiap 2 detik
        mHandler.postDelayed(this::captureAndAnalyze, 2000);
    }

    private void captureAndAnalyze() {
        try {
            Image image = mImageReader.acquireLatestImage();
            if (image != null) {
                Bitmap bitmap = imageToBitmap(image);
                image.close();

                if (bitmap != null) {
                    analyzeScreen(bitmap);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Schedule next capture
        mHandler.postDelayed(this::captureAndAnalyze, 2000);
    }

    private Bitmap imageToBitmap(Image image) {
        Image.Plane[] planes = image.getPlanes();
        ByteBuffer buffer = planes[0].getBuffer();
        int pixelStride = planes[0].getPixelStride();
        int rowStride = planes[0].getRowStride();
        int rowPadding = rowStride - pixelStride * mWidth;

        Bitmap bitmap = Bitmap.createBitmap(
                mWidth + rowPadding / pixelStride,
                mHeight, Bitmap.Config.ARGB_8888);
        bitmap.copyPixelsFromBuffer(buffer);
        return bitmap;
    }

    private void analyzeScreen(Bitmap screen) {
        List<CardDetector.DetectedCard> detected = CardDetector.detectCards(screen);

        if (detected.size() < 2) {
            updateOverlay("Mendeteksi kartu...", "", 0, Color.GRAY);
            return;
        }

        // Pisahkan hole cards & community cards
        List<PokerLogic.Card> holeCards = new java.util.ArrayList<>();
        List<PokerLogic.Card> communityCards = new java.util.ArrayList<>();

        // 2 kartu pertama = hole cards, sisanya community
        for (int i = 0; i < detected.size(); i++) {
            if (i < 2) holeCards.add(detected.get(i).card);
            else communityCards.add(detected.get(i).card);
        }

        PokerLogic.Result result = PokerLogic.analyze(holeCards, communityCards, 4);

        int color;
        switch (result.action) {
            case "RAISE": color = Color.GREEN; break;
            case "CALL": color = Color.YELLOW; break;
            default: color = Color.RED; break;
        }

        updateOverlay(result.action, result.reason, result.confidence, color);
    }

    private void updateOverlay(String action, String reason, int confidence, int color) {
        mHandler.post(() -> {
            TextView tvAction = mOverlayView.findViewById(R.id.tvAction);
            TextView tvReason = mOverlayView.findViewById(R.id.tvReason);
            TextView tvConfidence = mOverlayView.findViewById(R.id.tvConfidence);

            tvAction.setText(action);
            tvAction.setTextColor(color);
            tvReason.setText(reason);
            tvConfidence.setText(confidence + "%");
        });
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Poker Assistant", NotificationManager.IMPORTANCE_LOW);
        NotificationManager mgr = getSystemService(NotificationManager.class);
        mgr.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Poker Assistant")
                .setContentText("Sedang berjalan...")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build();
    }

    @Override
    public void onDestroy() {
        if (mProjection != null) mProjection.stop();
        if (mVirtualDisplay != null) mVirtualDisplay.release();
        if (mImageReader != null) mImageReader.close();
        if (mOverlayView != null) mWindowManager.removeView(mOverlayView);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
