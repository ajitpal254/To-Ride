package com.example.registration;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Shown once after a paid checkout. Explore is directly underneath. */
public class BookingConfirmed extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_confirmed);
        ((TextView) findViewById(R.id.tvBooking)).setText(getString(R.string.confirmed_detail,
                getIntent().getIntExtra("hours", 0), getIntent().getStringExtra("amount")));
        findViewById(R.id.btnViewTrips).setOnClickListener(v -> {
            startActivity(new Intent(this, TripHistory.class));
            finish();
        });
        findViewById(R.id.btnExplore).setOnClickListener(v -> finish());
    }
}
