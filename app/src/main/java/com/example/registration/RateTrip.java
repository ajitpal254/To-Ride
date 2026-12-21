package com.example.registration;

import android.content.Intent;
import android.os.Bundle;
import android.widget.RatingBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.FirebaseDatabase;

public class RateTrip extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rate_trip);
        String tripId = getIntent().getStringExtra("tripId");
        if (tripId == null) {
            finish();
            return;
        }
        findViewById(R.id.btnReport).setOnClickListener(v ->
                startActivity(new Intent(this, ReportTrip.class).putExtra("tripId", tripId)));
        RatingBar bar = findViewById(R.id.ratingBar);
        findViewById(R.id.btnSubmitRating).setOnClickListener(v -> {
            int rating = Math.round(bar.getRating());
            if (!Trips.validRating(rating)) {
                Toast.makeText(this, R.string.rate_pick, Toast.LENGTH_SHORT).show();
                return;
            }
            FirebaseDatabase.getInstance().getReference("Trips").child(tripId).child("rating").setValue(rating)
                    .addOnSuccessListener(x -> {
                        Toast.makeText(this, R.string.rate_thanks, Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, R.string.rate_failed, Toast.LENGTH_LONG).show());
        });
    }
}
