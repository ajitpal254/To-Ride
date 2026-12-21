package com.example.registration;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class UserTime extends AppCompatActivity {

    static final int MIN_HOURS = 1;
    static final int MAX_HOURS = 12;

    private int hours = 2;
    private TextView tvHours;
    private TextView tvTotal;

    /** $5 per hour, 13% fee on that, plus a $3 booking fee. */
    static double price(int hours) {
        return hours * 5 + hours * 0.13 + 3;
    }

    static int clampHours(int hours) {
        return Math.max(MIN_HOURS, Math.min(MAX_HOURS, hours));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_time);
        tvHours = findViewById(R.id.tvHours);
        tvTotal = findViewById(R.id.pay);

        findViewById(R.id.btnLess).setOnClickListener(v -> setHours(hours - 1));
        findViewById(R.id.btnMore).setOnClickListener(v -> setHours(hours + 1));
        findViewById(R.id.btnContinue).setOnClickListener(v -> {
            Intent in = new Intent(UserTime.this, BillingActivity.class);
            // Locale.US keeps a dot decimal for the payment server
            in.putExtra("title", String.format(Locale.US, "%.2f", price(hours)));
            in.putExtra("hours", hours);
            in.putExtra("lender", getIntent().getStringExtra("lender"));
            startActivity(in);
        });
        setHours(hours);
    }

    private void setHours(int value) {
        hours = clampHours(value);
        tvHours.setText(getString(R.string.time_hours, hours));
        tvTotal.setText(getString(R.string.time_total, String.format(Locale.US, "%.2f", price(hours))));
    }
}
