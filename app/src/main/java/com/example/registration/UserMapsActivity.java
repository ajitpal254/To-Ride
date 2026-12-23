package com.example.registration;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Explore tab, and the first screen after signing in: nearby bikes on a map and in a list. */
public class UserMapsActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static class Bike {
        String lender;
        double latitude, longitude;
        float metres = -1; // unknown until the phone's location is
    }

    private final List<Bike> bikes = new ArrayList<>();
    private ArrayAdapter<Bike> adapter;
    private Location here;

    private final ActivityResultLauncher<String[]> askPermissions =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), grants -> locate());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_maps);
        Tabs.setup(this, R.id.tab_explore);
        PushService.register(this);
        findViewById(R.id.btnSos).setOnClickListener(v -> startActivity(new Intent(this, SosActivity.class)));

        adapter = new ArrayAdapter<Bike>(this, 0, bikes) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View row = convertView != null ? convertView
                        : LayoutInflater.from(getContext()).inflate(R.layout.item_bike, parent, false);
                Bike bike = bikes.get(position);
                ((TextView) row.findViewById(R.id.tvBikeDistance)).setText(bike.metres < 0
                        ? getString(R.string.explore_rent) : getString(R.string.explore_distance, bike.metres / 1000));
                return row;
            }
        };
        ListView list = findViewById(R.id.bikes);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, position, id) -> rent(bikes.get(position).lender));

        ((SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map)).getMapAsync(this);

        // Asked in one go: a second request while one is open would be dropped. The system remembers the answers.
        if (savedInstanceState == null) {
            askPermissions.launch(Build.VERSION.SDK_INT >= 33
                    ? new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS}
                    : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        } else {
            locate();
        }
    }

    private void locate() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).addOnSuccessListener(location -> {
            here = location;
            refresh();
        });
    }

    private void refresh() {
        if (here != null) {
            float[] result = new float[1];
            for (Bike bike : bikes) {
                Location.distanceBetween(here.getLatitude(), here.getLongitude(), bike.latitude, bike.longitude, result);
                bike.metres = result[0];
            }
            Collections.sort(bikes, (a, b) -> Float.compare(a.metres, b.metres));
        }
        adapter.notifyDataSetChanged();
        findViewById(R.id.bikes).setVisibility(bikes.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.tvNoBikes).setVisibility(bikes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void rent(String lender) {
        startActivity(new Intent(this, UserTime.class).putExtra("lender", lender));
    }

    @Override
    public void onMapReady(GoogleMap map) {
        LatLng start = new LatLng(43.670670, -79.791290); // map start only, no marker
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(start, 10));
        map.setOnMarkerClickListener(marker -> {
            if (marker.getTag() instanceof String) rent((String) marker.getTag());
            return false;
        });
        // approximate lender areas only; exact locations and profiles are owner-only
        FirebaseDatabase.getInstance().getReference("Listings").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                map.clear();
                bikes.clear();
                FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
                for (DataSnapshot item : snapshot.getChildren()) {
                    Double latitude = item.child("latitude").getValue(Double.class);
                    Double longitude = item.child("longitude").getValue(Double.class);
                    if (latitude == null || longitude == null) continue;
                    if (me != null && me.getUid().equals(item.getKey())) continue; // you cannot rent your own bike
                    Bike bike = new Bike();
                    bike.lender = item.getKey();
                    bike.latitude = latitude;
                    bike.longitude = longitude;
                    bikes.add(bike);
                    Marker marker = map.addMarker(new MarkerOptions().position(new LatLng(latitude, longitude))
                            .title(getString(R.string.explore_bike)));
                    if (marker != null) marker.setTag(bike.lender);
                }
                refresh();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        });
    }
}
