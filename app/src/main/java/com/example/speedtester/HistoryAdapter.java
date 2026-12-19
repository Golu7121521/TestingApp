package com.example.speedtester;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Custom adapter that renders one history row per SpeedTestResult. */
public class HistoryAdapter extends ArrayAdapter<SpeedTestResult> {

    private final LayoutInflater inflater;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    public HistoryAdapter(Context context, List<SpeedTestResult> items) {
        super(context, 0, items);
        inflater = LayoutInflater.from(context);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_history, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        SpeedTestResult r = getItem(position);
        if (r != null) {
            holder.date.setText(dateFormat.format(new Date(r.getTimestamp())));
            holder.ping.setText(String.format(Locale.ENGLISH, "%.1f", r.getPingMs()));
            holder.jitter.setText(String.format(Locale.ENGLISH, "%.1f", r.getJitterMs()));
            holder.download.setText(String.format(Locale.ENGLISH, "%.2f", r.getDownloadMbps()));
            holder.upload.setText(String.format(Locale.ENGLISH, "%.2f", r.getUploadMbps()));
            holder.meta.setText("Network: " + r.getNetworkType()
                    + "  |  Server: " + r.getServerHost());
        }
        return convertView;
    }

    static class ViewHolder {
        final TextView date, ping, jitter, download, upload, meta;

        ViewHolder(View root) {
            date = root.findViewById(R.id.tvDate);
            ping = root.findViewById(R.id.tvPing);
            jitter = root.findViewById(R.id.tvJitter);
            download = root.findViewById(R.id.tvDownload);
            upload = root.findViewById(R.id.tvUpload);
            meta = root.findViewById(R.id.tvMeta);
        }
    }
}
