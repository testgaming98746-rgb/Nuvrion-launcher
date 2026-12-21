package com.nuvrion.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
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

        downloadButton = new Button(this);
        downloadButton.setText("PREPARE VERSION");

        downloadButton.setOnClickListener(v -> prepareVersion());

        Button playButton = new Button(this);
        playButton.setText("PLAY");

        playButton.setOnClickListener(v ->
            Toast.makeText(
                this,
                "Minecraft engine is not installed yet.",
                Toast.LENGTH_SHORT
            ).show()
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
        root.addView(downloadButton, params);

        params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = 12;

        root.addView(playButton, params);

        setContentView(root);
    }

    private void prepareVersion() {

        downloadButton.setEnabled(false);
        downloadButton.setText("PLEASE WAIT...");
        status.setText("Fetching official Minecraft metadata...");

        executor.execute(() -> {

            try {
                byte[] manifestBytes = fetch(MANIFEST_URL);

                JSONObject manifest =
                    new JSONObject(new String(manifestBytes, "UTF-8"));

                JSONArray versions = manifest.getJSONArray("versions");

                String versionUrl = null;
                String expectedSha1 = null;

                for (int i = 0; i < versions.length(); i++) {

                    JSONObject item = versions.getJSONObject(i);

                    if (VERSION.equals(item.optString("id"))
                        && "release".equals(item.optString("type"))) {

                        versionUrl = item.getString("url");
                        expectedSha1 = item.optString("sha1");
                        break;
                    }
                }

                if (versionUrl == null) {
                    throw new Exception("Minecraft version not found.");
                }

                updateStatus("Downloading version metadata...");

                byte[] versionBytes = fetch(versionUrl);

                if (expectedSha1 != null && !expectedSha1.isEmpty()) {

                    String actualSha1 = sha1(versionBytes);

                    if (!actualSha1.equalsIgnoreCase(expectedSha1)) {
                        throw new Exception("Metadata checksum failed.");
                    }
                }

                JSONObject versionJson =
                    new JSONObject(new String(versionBytes, "UTF-8"));

                if (!VERSION.equals(versionJson.optString("id"))) {
                    throw new Exception("Unexpected version metadata.");
                }

                File directory = new File(
                    getFilesDir(),
                    "minecraft/versions/" + VERSION
                );

                if (!directory.exists() && !directory.mkdirs()) {
                    throw new Exception("Could not create version folder.");
                }

                File output = new File(directory, VERSION + ".json");

                try (FileOutputStream stream =
                         new FileOutputStream(output)) {
                    stream.write(versionBytes);
                }

                updateStatus(
                    "Metadata Ready: " + VERSION +
                    "\nSHA-1 Verified\nSaved successfully."
                );

                handler.post(() -> {
                    downloadButton.setText("METADATA READY");
                    downloadButton.setEnabled(true);
                });

            } catch (Exception e) {

                updateStatus("Download failed: " + e.getMessage());

                handler.post(() -> {
                    downloadButton.setText("RETRY DOWNLOAD");
                    downloadButton.setEnabled(true);
                });
            }
        });
    }

    private byte[] fetch(String address) throws Exception {

        HttpURLConnection connection =
            (HttpURLConnection) new URL(address).openConnection();

        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty(
            "User-Agent", "NuvrionLauncher/0.1"
        );

        try {
            int response = connection.getResponseCode();

            if (response != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP error: " + response);
            }

            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output =
                     new ByteArrayOutputStream()) {

                byte[] buffer = new byte[8192];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }

                return output.toByteArray();
            }

        } finally {
            connection.disconnect();
        }
    }

    private String sha1(byte[] data) throws Exception {

        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        byte[] hash = digest.digest(data);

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
