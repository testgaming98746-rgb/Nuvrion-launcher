package com.nuvrion.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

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
        version.setText("Selected Version: 1.21.8");
        version.setTextSize(18);
        version.setTextColor(Color.WHITE);
        version.setGravity(Gravity.CENTER);

        TextView status = new TextView(this);
        status.setText("Installation Status: Not Installed");
        status.setTextSize(14);
        status.setTextColor(Color.LTGRAY);
        status.setGravity(Gravity.CENTER);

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

        params.topMargin = 32;
        root.addView(playButton, params);

        setContentView(root);
    }
}
