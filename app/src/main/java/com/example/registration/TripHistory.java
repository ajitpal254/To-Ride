package com.example.registration;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TripHistory extends AppCompatActivity {

    static class Trip {
        String id;
        long hours;
        double amount;
        long startedAt;
        int rating; // 0 = not rated
    }

    private final List<Trip> trips = new ArrayList<>();
    private ArrayAdapter<Trip> adapter;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trip_history);
        Tabs.setup(this, R.id.tab_trips);
        empty = findViewById(R.id.tvEmpty);
        ListView list = findViewById(R.id.list);
        adapter = new ArrayAdapter<Trip>(this, 0, trips) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View row = convertView != null ? convertView
                        : LayoutInflater.from(getContext()).inflate(R.layout.item_trip, parent, false);
                Trip t = getItem(position);
                ((TextView) row.findViewById(R.id.tvTripTitle)).setText(
                        getString(R.string.trip_title, (int) t.hours, String.format(Locale.US, "%.2f", t.amount)));
                ((TextView) row.findViewById(R.id.tvTripDate)).setText(
                        DateFormat.getMediumDateFormat(getContext()).format(new Date(t.startedAt)));
                ((TextView) row.findViewById(R.id.tvTripRating)).setText(
                        t.rating > 0 ? Trips.stars(t.rating) : getString(R.string.trip_rate));
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Trip t = trips.get(pos);
            if (t.rating == 0) startActivity(new Intent(this, RateTrip.class).putExtra("tripId", t.id));
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        load();
    }

    private void load() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        // The rules only allow listing trips queried by your own uid.
        FirebaseDatabase.getInstance().getReference("Trips")
                .orderByChild("renterUid").equalTo(user.getUid())
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        trips.clear();
                        for (DataSnapshot item : snapshot.getChildren()) {
                            Trip t = new Trip();
                            t.id = item.getKey();
                            Long h = item.child("hours").getValue(Long.class);
                            Double a = item.child("amount").getValue(Double.class);
                            Long s = item.child("startedAt").getValue(Long.class);
                            Long r = item.child("rating").getValue(Long.class);
                            if (h == null || a == null || s == null) continue;
                            t.hours = h;
                            t.amount = a;
                            t.startedAt = s;
                            t.rating = r == null ? 0 : r.intValue();
                            trips.add(t);
                        }
                        Collections.sort(trips, (x, y) -> Long.compare(y.startedAt, x.startedAt));
                        adapter.notifyDataSetChanged();
                        empty.setVisibility(trips.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        empty.setText(R.string.trip_load_failed);
                        empty.setVisibility(View.VISIBLE);
                    }
                });
    }
}
