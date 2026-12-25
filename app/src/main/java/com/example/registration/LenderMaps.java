package com.example.registration;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.squareup.picasso.Picasso;

/** The Lend tab: photo of the bike, the area riders will see, and going on or offline. */
public class LenderMaps extends AppCompatActivity {
    private ActivityResultLauncher<String> pickImage;
    private ActivityResultLauncher<String[]> requestLocation;
    private DatabaseReference listing;
    private StorageReference photo;
    private ValueEventListener statusListener;
    private LocationHelper area; // already rounded; the exact position is never kept
    private boolean online;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        pickImage = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) upload(uri);
        });
        requestLocation = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), grants -> {
            if (grants.containsValue(true)) locate();
        });
        setContentView(R.layout.activity_lender_maps);
        Tabs.setup(this, R.id.tab_lend);
        listing = FirebaseDatabase.getInstance().getReference("Listings/" + user.getUid());
        photo = FirebaseStorage.getInstance().getReference("users/" + user.getUid() + "/BikeLending.jpg");

        findViewById(R.id.imgb).setOnClickListener(v -> pickImage.launch("image/*"));
        findViewById(R.id.btnOnline).setOnClickListener(v -> toggle());
        photo.getDownloadUrl().addOnSuccessListener(this::showPhoto); // fails quietly when there is none yet

        if (hasLocationPermission()) {
            locate();
        } else {
            requestLocation.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (listing == null) return;
        statusListener = listing.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                show(snapshot.exists());
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                toast(R.string.lend_failed);
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (statusListener != null) listing.removeEventListener(statusListener);
    }

    private void show(boolean isOnline) {
        online = isOnline;
        ((TextView) findViewById(R.id.tvStatus)).setText(isOnline ? R.string.lend_status_on : R.string.lend_status_off);
        ((TextView) findViewById(R.id.tvStatusNote)).setText(isOnline ? R.string.lend_status_on_sub : R.string.lend_status_off_sub);
        ((Button) findViewById(R.id.btnOnline)).setText(isOnline ? R.string.lend_go_offline : R.string.lend_go_online);
    }

    private void toggle() {
        if (online) {
            listing.removeValue().addOnCompleteListener(t ->
                    toast(t.isSuccessful() ? R.string.lend_offline : R.string.lend_failed));
        } else if (area == null) {
            toast(R.string.lend_no_location);
            if (hasLocationPermission()) locate();
        } else {
            listing.setValue(area).addOnCompleteListener(t ->
                    toast(t.isSuccessful() ? R.string.lend_online : R.string.lend_failed));
        }
    }

    private boolean hasLocationPermission() {
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @android.annotation.SuppressLint("MissingPermission") // checked by hasLocationPermission
    private void locate() {
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(this, location -> {
                    if (location == null) return;
                    // ~1 km precision: renters see an area, never the exact address
                    area = new LocationHelper(LocationHelper.approximate(location.getLatitude()),
                            LocationHelper.approximate(location.getLongitude()));
                    LatLng centre = new LatLng(area.getLatitude(), area.getLongitude());
                    ((SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.google_map)).getMapAsync(map -> {
                        map.clear();
                        map.moveCamera(CameraUpdateFactory.newLatLngZoom(centre, 12.5f));
                        map.addCircle(new CircleOptions().center(centre).radius(1000)
                                .strokeColor(getColor(R.color.colorPrimaryDark)).strokeWidth(4f)
                                .fillColor(0x55FFC000));
                    });
                });
    }

    private void upload(Uri image) {
        photo.putFile(image)
                .addOnSuccessListener(x -> showPhoto(image))
                .addOnFailureListener(e -> toast(R.string.lend_photo_failed));
    }

    private void showPhoto(Uri uri) {
        if (isDestroyed()) return;
        ImageButton button = findViewById(R.id.imgb);
        Picasso.get().load(uri).fit().centerCrop().into(button);
        findViewById(R.id.tvAddPhoto).setVisibility(android.view.View.GONE);
    }

    private void toast(int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
