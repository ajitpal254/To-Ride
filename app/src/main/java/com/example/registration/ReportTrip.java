package com.example.registration;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Map;

public class ReportTrip extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_trip);
        String tripId = getIntent().getStringExtra("tripId");
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (tripId == null || user == null) {
            finish();
            return;
        }
        EditText etText = findViewById(R.id.etReport);
        findViewById(R.id.btnSendReport).setOnClickListener(v -> {
            String text = etText.getText().toString().trim();
            if (!Trips.validReportText(text)) {
                Toast.makeText(this, R.string.report_too_short, Toast.LENGTH_SHORT).show();
                return;
            }
            Map<String, Object> report = new HashMap<>();
            report.put("renterUid", user.getUid());
            report.put("tripId", tripId);
            report.put("text", text);
            report.put("createdAt", ServerValue.TIMESTAMP);
            DatabaseReference ref = FirebaseDatabase.getInstance().getReference("Reports").push();
            v.setEnabled(false);
            ref.setValue(report)
                    .addOnSuccessListener(x -> {
                        Toast.makeText(this, R.string.report_sent, Toast.LENGTH_LONG).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        v.setEnabled(true);
                        Toast.makeText(this, R.string.report_failed, Toast.LENGTH_LONG).show();
                    });
        });
    }
}
