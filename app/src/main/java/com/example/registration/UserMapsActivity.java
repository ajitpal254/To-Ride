package com.example.registration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.ListViewAutoScrollHelper;
import androidx.fragment.app.FragmentActivity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;

public class UserMapsActivity extends FragmentActivity implements OnMapReadyCallback {

    // private GoogleMap mMap;
    private GoogleMap mmap;
    FirebaseAuth fauth;




    ArrayList<LatLng> arrayList = new ArrayList<LatLng>();
    LatLng sydney=new LatLng(-34,151);
    LatLng Teamworth=new LatLng(-31.083332,150.916672);
    LatLng Newcastle=new LatLng(-32.916668,151.750000);
    LatLng Brisbane=new LatLng(-27.470125,153.021072);
    LatLng Dubbo=new LatLng(-32.256943,148.601105);

    ArrayList<String> title=new ArrayList<String>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_maps);
        fauth = FirebaseAuth.getInstance();
        // Obtain the SupportMapFragment and get notified when the map is ready to be used.
        arrayList.add(sydney);
        arrayList.add(Teamworth);
        arrayList.add(Newcastle);
        arrayList.add(Brisbane);
        arrayList.add(Dubbo);

        //   myListView=findViewById(R.id.);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        mapFragment.getMapAsync(this);

        title.add("sydney");
        title.add("Teamworth");
        title.add("Newcastle");
        title.add("Brisbane");
        title.add("Dubbo");

    }


    /**
     * Manipulates the map once available.
     * This callback is triggered when the map is ready to be used.
     * This is where we can add markers or lines, add listeners or move the camera. In this case,
     * we just add a marker near Sydney, Australia.
     * If Google Play services is not installed on the device, the user will be prompted to install
     * it inside the SupportMapFragment. This method will only be triggered once the user has
     * installed Google Play services and returned to the app.
     */
    @Override
    public void onMapReady(GoogleMap googleMap) {
        mmap = googleMap;

        LatLng cnTower = new LatLng(43.6426, -79.3871);
        mmap.addMarker(new MarkerOptions().position(cnTower).title("CN Tower"));
        //  mmap.moveCamera(CameraUpdateFactory.newLatLng(cnTower));

        LatLng lambtonCollege = new LatLng(43.7733, -79.3359);
        mmap.addMarker(new MarkerOptions().position(lambtonCollege).title("Lambton College"));
        //  mmap.moveCamera(CameraUpdateFactory.newLatLng(lambtonCollege));

        LatLng uniToronto = new LatLng(43.6629, -79.3957);
        mmap.addMarker(new MarkerOptions().position(uniToronto).title("University of Toronto"));
        //  mmap.moveCamera(CameraUpdateFactory.newLatLng(uniToronto));

        LatLng etonCenter = new LatLng(-43.6544, -79.3807);
        mmap.addMarker(new MarkerOptions().position(etonCenter).title("Eton Center"));
        //  mmap.moveCamera(CameraUpdateFactory.newLatLng(etonCenter));

        LatLng museum = new LatLng(43.6677, -79.3948);
        mmap.addMarker(new MarkerOptions().position(museum).title("Royal Ontario Museum"));
      //  mmap.moveCamera(CameraUpdateFactory.newLatLng(museum));

        LatLng defaultCenter = new LatLng(43.670670, -79.791290); // map start only, no marker
          mmap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultCenter,10));

        //mmap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultCenter,10));

      //  mmap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultCenter,10));
        // approximate lender areas only; exact locations and profiles are owner-only
        FirebaseDatabase.getInstance().getReference("Listings").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                for (DataSnapshot item : dataSnapshot.getChildren()) {
                    Double latitude = item.child("latitude").getValue(Double.class);
                    Double longitude = item.child("longitude").getValue(Double.class);
                    if (latitude == null || longitude == null) continue;
                    mmap.addMarker(new MarkerOptions().position(new LatLng(latitude, longitude)).title("Bike nearby"));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
            }
        });

        mmap.setOnMarkerClickListener(new GoogleMap.OnMarkerClickListener() {
            @Override
            public boolean onMarkerClick(Marker marker) {
                String markertitle=marker.getTitle();
                //    Toast.makeText(UserMapsActivity.this, "waheguru "+markertitle, Toast.LENGTH_SHORT).show();
                Intent i=new Intent(UserMapsActivity.this,UserTime.class);
                i.putExtra("title",markertitle);
                startActivity(i);
                return false;
            }
        });

        //  mmap = googleMap;
        //

    }


}
