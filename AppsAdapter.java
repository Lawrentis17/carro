package com.minimal.carlauncher;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppsAdapter extends BaseAdapter {

    private final Context context;
    private final PackageManager pm;
    private final LayoutInflater inflater;
    private final List<AppItem> items = new ArrayList<>();
    private final LruCache<String, Bitmap> iconCache;
    private final ExecutorService iconExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final int iconPx;

    public AppsAdapter(Context context) {
        this.context = context.getApplicationContext();
        this.pm = this.context.getPackageManager();
        this.inflater = LayoutInflater.from(context);

        float density = context.getResources().getDisplayMetrics().density;
        this.iconPx = Math.round(48 * density);

        // Cache ligero: maximo 3 MB para iconos escalados en radios con poca RAM
        this.iconCache = new LruCache<String, Bitmap>(3 * 1024 * 1024) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    public void setApps(List<AppItem> newApps) {
        items.clear();
        if (newApps != null) {
            items.addAll(newApps);
        }
        notifyDataSetChanged();
    }

    public void clearCache() {
        iconCache.evictAll();
    }

    public void shutdown() {
        iconExecutor.shutdownNow();
        iconCache.evictAll();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public AppItem getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        final ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_app, parent, false);
            holder = new ViewHolder();
            holder.icon = convertView.findViewById(R.id.app_icon);
            holder.label = convertView.findViewById(R.id.app_label);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        final AppItem item = items.get(position);
        holder.label.setText(item.label);
        final String key = item.packageName + "/" + item.activityName;
        holder.boundKey = key;

        Bitmap cached = iconCache.get(key);
        if (cached != null) {
            holder.icon.setImageBitmap(cached);
        } else {
            holder.icon.setImageDrawable(null);
            iconExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    final Bitmap bmp = loadScaledIcon(item);
                    if (bmp != null) {
                        iconCache.put(key, bmp);
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (key.equals(holder.boundKey)) {
                                    holder.icon.setImageBitmap(bmp);
                                }
                            }
                        });
                    }
                }
            });
        }
        return convertView;
    }

    private Bitmap loadScaledIcon(AppItem item) {
        try {
            Drawable d = pm.getActivityIcon(new ComponentName(item.packageName, item.activityName));
            if (d instanceof BitmapDrawable) {
                Bitmap src = ((BitmapDrawable) d).getBitmap();
                if (src != null) {
                    return Bitmap.createScaledBitmap(src, iconPx, iconPx, true);
                }
            }
            Bitmap bmp = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            d.setBounds(0, 0, iconPx, iconPx);
            d.draw(canvas);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    static class ViewHolder {
        ImageView icon;
        TextView label;
        String boundKey;
    }
}
