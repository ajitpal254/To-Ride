package com.example.registration;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;

/** The Profile tab. */
public class UserProfile extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_profile);
        Tabs.setup(this, R.id.tab_profile);
        findViewById(R.id.rowBike).setOnClickListener(v -> {
            startActivity(new Intent(this, LenderMaps.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
            finish();
        });
        findViewById(R.id.rowNotifications).setOnClickListener(v -> openNotificationSettings());
        findViewById(R.id.rowSos).setOnClickListener(v -> startActivity(new Intent(this, SosActivity.class)));
        findViewById(R.id.btnSignOut).setOnClickListener(v -> signOut(user.getUid()));

        ImageView avatar = findViewById(R.id.userimg);
        FirebaseStorage.getInstance().getReference("users/" + user.getUid() + "/profile.jpg")
                .getBytes(5 * 1024 * 1024)
                .addOnSuccessListener(this, bytes -> // no photo yet keeps the placeholder
                        avatar.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length)));

        FirebaseDatabase.getInstance().getReference("Users/" + user.getUid())
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        ((TextView) findViewById(R.id.txt1)).setText(snapshot.child("name").getValue(String.class));
                        ((TextView) findViewById(R.id.txt2)).setText(snapshot.child("phoneNo").getValue(String.class));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                    }
                });
    }

    private void openNotificationSettings() {
        startActivity(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void signOut(String uid) {
        // Drop this device's push token first, while still signed in, so it stops getting booking alerts.
        FirebaseDatabase.getInstance().getReference("Tokens").child(uid).removeValue();
        FirebaseAuth.getInstance().signOut();
        startActivity(new Intent(this, Login.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
}
