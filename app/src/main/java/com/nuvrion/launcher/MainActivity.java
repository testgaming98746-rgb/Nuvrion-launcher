package com.nuvrion.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String VERSION = "1.21.8";

    private static final String MANIFEST_URL =
        "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private TextView status;
    private Button downloadButton;
    private ProgressBar progressBar;

    private final ExecutorService executor =
        Executors.newSingleThreadExecutor();

    private final Handler handler =
        new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(32, 32, 32, 32);
        root.setBackgroundColor(Color.rgb(18, 18, 24));

        TextView title = new TextView(this);
        title.setText("NUVRION LAUNCHER");
        title.setTextSize(26);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(this);
        subtitle.setText("Minecraft Java Edition");
        subtitle.setTextSize(16);
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);

        TextView version = new TextView(this);
        version.setText("Selected Version: " + VERSION);
        version.setTextSize(18);
        version.setTextColor(Color.WHITE);
        version.setGravity(Gravity.CENTER);

        status = new TextView(this);
        status.setText("Installation Status: Not Installed");
        status.setTextSize(14);
        status.setTextColor(Color.LTGRAY);
        status.setGravity(Gravity.CENTER);

        progressBar = new ProgressBar(this, null,
            android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);

        downloadButton = new Button(this);
        downloadButton.setText("DOWNLOAD GAME FILES");
        downloadButton.setOnClickListener(v -> prepareVersion());

        Button playButton = new Button(this);
        playButton.setText("PLAY");
        playButton.setOnClickListener(v ->
            Toast.makeText(this,
                "Minecraft engine is not installed yet.",
                Toast.LENGTH_SHORT).show()
        );

        root.addView(title);
        root.addView(subtitle);
        root.addView(version);
        root.addView(status);

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );

        params.topMargin = 28;
        root.addView(progressBar, params);
        root.addView(downloadButton, params);
        root.addView(playButton, params);

        setContentView(root);
    }

    private void prepareVersion() {
        downloadButton.setEnabled(false);
        progressBar.setProgress(0);
        updateStatus("Preparing Minecraft " + VERSION + "...");

        executor.execute(() -> {
            try {
                JSONObject manifest =
                    new JSONObject(new String(
                        fetch(MANIFEST_URL), "UTF-8"));

                JSONArray versions = manifest.getJSONArray("versions");
                JSONObject selected = null;

                for (int i = 0; i < versions.length(); i++) {
                    JSONObject item = versions.getJSONObject(i);

                    if (VERSION.equals(item.getString("id"))) {
                        selected = item;
                        break;
                    }
                }

                if (selected == null) {
                    throw new Exception("Version not found");
                }

                byte[] versionData = fetch(
                    selected.getString("url"));

                if (!sha1(versionData).equalsIgnoreCase(
                    selected.getString("sha1"))) {
                    throw new Exception("Metadata SHA-1 mismatch");
                }

                JSONObject versionJson =
                    new JSONObject(new String(versionData, "UTF-8"));

                File base = new File(getFilesDir(),
                    "minecraft/versions/" + VERSION);

                if (!base.exists() && !base.mkdirs()) {
                    throw new Exception("Cannot create version folder");
                }

                saveBytes(new File(base, VERSION + ".json"),
                    versionData);

                updateStatus("Downloading Minecraft client...");

                JSONObject client =
                    versionJson.getJSONObject("downloads")
                        .getJSONObject("client");

                downloadVerified(
                    client.getString("url"),
                    new File(base, "client.jar"),
                    client.getString("sha1"),
                    0, 75
                );

                updateStatus("Downloading asset index...");

                JSONObject assetIndex =
                    versionJson.getJSONObject("assetIndex");

                File indexFolder = new File(getFilesDir(),
                    "minecraft/assets/indexes");

                if (!indexFolder.exists() && !indexFolder.mkdirs()) {
                    throw new Exception("Cannot create index folder");
                }

                downloadVerified(
                    assetIndex.getString("url"),
                    new File(indexFolder,
                        assetIndex.getString("id") + ".json"),
                    assetIndex.getString("sha1"),
                    75, 100
                );

                updateStatus("Game files downloaded and verified!");
                handler.post(() -> {
                    progressBar.setProgress(100);
                    downloadButton.setEnabled(true);
                });

            } catch (Exception e) {
                updateStatus("Download failed: " + e.getMessage());
                handler.post(() ->
                    downloadButton.setEnabled(true));
            }
        });
    }

    private void downloadVerified(
        String address,
        File destination,
        String expectedSha1,
        int start,
        int end
    ) throws Exception {

        File parent = destination.getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new Exception("Cannot create download folder");
        }

        File temp = new File(destination.getAbsolutePath() + ".part");
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                new URL(address).openConnection();

            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.connect();

            if (connection.getResponseCode() != 200) {
                throw new Exception("HTTP " +
                    connection.getResponseCode());
            }

            long total = connection.getContentLengthLong();
            long downloaded = 0;

            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(temp)) {

                byte[] buffer = new byte[8192];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    downloaded += count;

                    if (total > 0) {
                        int progress = start +
                            (int) ((downloaded * (end - start)) / total);

                        final int value = Math.min(end, progress);
                        handler.post(() ->
                            progressBar.setProgress(value));
                    }
                }

                output.flush();
            }

            if (!sha1File(temp).equalsIgnoreCase(expectedSha1)) {
                throw new Exception("SHA-1 verification failed");
            }

            if (destination.exists() && !destination.delete()) {
                throw new Exception("Cannot replace old file");
            }

            if (!temp.renameTo(destination)) {
                throw new Exception("Cannot save verified file");
            }

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
            if (temp.exists()) {
                temp.delete();
            }
        }
    }

    private byte[] fetch(String address) throws Exception {
        HttpURLConnection connection =
            (HttpURLConnection) new URL(address).openConnection();

        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);

        try (InputStream input = connection.getInputStream();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            return output.toByteArray();

        } finally {
            connection.disconnect();
        }
    }

    private void saveBytes(File file, byte[] data)
        throws Exception {

        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(data);
        }
    }

    private String sha1File(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");

        try (InputStream input = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }

        return bytesToHex(digest.digest());
    }

    private String sha1(byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        return bytesToHex(digest.digest(data));
    }

    private String bytesToHex(byte[] hash) {
        StringBuilder result = new StringBuilder();

        for (byte b : hash) {
            result.append(String.format("%02x", b & 0xff));
        }

        return result.toString();
    }

    private void updateStatus(String message) {
        handler.post(() -> status.setText(message));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
