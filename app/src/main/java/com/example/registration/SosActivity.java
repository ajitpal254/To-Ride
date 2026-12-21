package com.example.registration;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.Locale;

public class SosActivity extends AppCompatActivity {

    private final ActivityResultLauncher<String> askLocation =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) shareWithLocation();
                else share(null); // still lets them ask for help without a location
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sos);
        String number = Sos.emergencyNumber(Locale.getDefault().getCountry());
        Button call = findViewById(R.id.btnCall);
        call.setText(getString(R.string.sos_call, number));
        // ACTION_DIAL only opens the dialer; the user presses call, so no phone permission is needed.
        call.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.sos_no_dialer, Toast.LENGTH_LONG).show();
            }
        });
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                shareWithLocation();
            } else {
                askLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        });
    }

    @SuppressWarnings("MissingPermission") // checked by the caller
    private void shareWithLocation() {
        Toast.makeText(this, R.string.sos_locating, Toast.LENGTH_SHORT).show();
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(new CurrentLocationRequest.Builder()
                        .setPriority(Priority.PRIORITY_HIGH_ACCURACY).setDurationMillis(8000).build(), null)
                .addOnSuccessListener(this::share)
                .addOnFailureListener(e -> share(null));
    }

    private void share(Location location) {
        String text = location == null ? Sos.helpMessage(null, null)
                : Sos.helpMessage(location.getLatitude(), location.getLongitude());
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, getString(R.string.sos_share_title)));
    }
}
