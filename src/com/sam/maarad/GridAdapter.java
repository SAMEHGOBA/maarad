package com.sam.maarad;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.List;

public class GridAdapter extends BaseAdapter {

    private final Context ctx;
    private final List<MediaRepo.Item> items = new ArrayList<MediaRepo.Item>();
    private int px;

    public GridAdapter(Context c, int thumbPx) {
        ctx = c;
        px = thumbPx;
    }

    public void setItems(List<MediaRepo.Item> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public List<MediaRepo.Item> items() {
        return items;
    }

    public void setThumbPx(int v) { if (v > 0 && v != px) { px = v; notifyDataSetChanged(); } }

    public int getCount() { return items.size(); }

    public Object getItem(int position) { return items.get(position); }

    public long getItemId(int position) { return position; }

    public View getView(int position, View convertView, ViewGroup parent) {
        ImageView iv;
        if (convertView == null) {
            iv = (ImageView) LayoutInflater.from(ctx).inflate(R.layout.item_image, parent, false);
        } else {
            iv = (ImageView) convertView;
        }
        MediaRepo.Item it = items.get(position);
        android.widget.AbsListView.LayoutParams lp = new android.widget.AbsListView.LayoutParams(px, px);
        iv.setLayoutParams(lp);
        iv.setTag(null);
        ThumbLoader.get(ctx).load(iv, it.uri, px);
        return iv;
    }
}
