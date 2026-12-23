package com.example.registration;

import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/** The bottom tabs shared by the four top-level screens. Explore stays underneath the others. */
final class Tabs {
    private Tabs() {}

    static void setup(AppCompatActivity activity, int selected) {
        BottomNavigationView tabs = activity.findViewById(R.id.tabs);
        tabs.setSelectedItemId(selected);
        tabs.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == selected) return true;
            Class<?> target = id == R.id.tab_lend ? LenderMaps.class
                    : id == R.id.tab_trips ? TripHistory.class
                    : id == R.id.tab_profile ? UserProfile.class : UserMapsActivity.class;
            Intent open = new Intent(activity, target).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
            if (id == R.id.tab_explore) open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(open);
            // Back from any tab returns to Explore
            if (selected != R.id.tab_explore) activity.finish();
            return false; // this screen keeps its own tab highlighted
        });
    }
}
