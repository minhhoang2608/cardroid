package vn.cardroid.slottest;

import android.media.MediaDescription;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.service.media.MediaBrowserService;
import java.util.ArrayList;
import java.util.List;

/** Puts a Cardroid icon in the Android Auto launcher. Opening it asks the reader to try again. */
public final class CarEntryService extends MediaBrowserService {
    private MediaSession session;

    @Override
    public void onCreate() {
        super.onCreate();
        session = new MediaSession(this, "cardroid");
        setSessionToken(session.getSessionToken());
    }

    @Override
    public void onDestroy() {
        session.release();
        super.onDestroy();
    }

    @Override
    public BrowserRoot onGetRoot(String client, int uid, Bundle hints) {
        return new BrowserRoot("root", null);
    }

    /** Android Auto loads the first tab when the app is opened, so opening the icon is the retry. */
    @Override
    public void onLoadChildren(String parent, Result<List<MediaBrowser.MediaItem>> result) {
        List<MediaBrowser.MediaItem> items = new ArrayList<>();
        if ("root".equals(parent)) {
            items.add(item("retry", "Cảnh báo", null));
        } else if ("retry".equals(parent)) {
            boolean ok = AlertService.running && AlertService.showingLive && !AlertService.lost;
            android.util.Log.i(AlertService.TAG, "opened in car, ok=" + ok);
            if (!ok) ask();
            if (!Hub.readerAlive()) {
                items.add(item("none1", "Bộ đọc trên điện thoại chưa chạy", "Mở Cardroid trên điện thoại, mục Thiết lập"));
            } else if (ok) {
                items.add(item("none2", "Cảnh báo đang chạy", "Quay lại bản đồ để xem"));
            } else {
                items.add(item("none3", "Đang chạy lại", "Quay lại bản đồ, chờ khoảng 10 giây"));
            }
        }
        result.sendResult(items);
    }

    private static MediaBrowser.MediaItem item(String id, String title, String subtitle) {
        return new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId(id)
                .setTitle(title).setSubtitle(subtitle).build(), MediaBrowser.MediaItem.FLAG_BROWSABLE);
    }

    static void ask() {
        android.util.Log.i(AlertService.TAG, "retry asked");
        Hub.paused = false;
        Hub.manual = true;
        Hub.retry = true;
    }
}
