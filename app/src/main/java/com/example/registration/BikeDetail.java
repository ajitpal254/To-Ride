package com.example.registration;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.squareup.picasso.Picasso;

public class BikeDetail extends AppCompatActivity {

    private ImageView userImage;
    private ImageView bikeImage;
    private TextView nameText;
    private TextView phoneText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bike_detail);

        userImage = findViewById(R.id.userimg);
        bikeImage = findViewById(R.id.bikeimg);
        nameText = findViewById(R.id.nametxt);
        phoneText = findViewById(R.id.phonetxt);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Please sign in to view bike details.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Optional lender uid: renters see the lender's bike (profile photos stay private to the owner).
        String lenderUid = getIntent().getStringExtra("uid");
        boolean own = lenderUid == null || lenderUid.equals(user.getUid());
        StorageReference userStorage = FirebaseStorage.getInstance()
                .getReference()
                .child("users")
                .child(own ? user.getUid() : lenderUid);

        if (own) {
            loadImage(userStorage.child("profile.jpg"), userImage);
        }
        loadImage(userStorage.child("BikeLending.jpg"), bikeImage);
    }

    private void loadImage(StorageReference imageReference, ImageView target) {
        imageReference.getDownloadUrl()
                .addOnSuccessListener(uri -> Picasso.get().load(uri).fit().centerCrop().into(target))
                .addOnFailureListener(error ->
                        Toast.makeText(BikeDetail.this,
                                "Unable to load image: " + error.getLocalizedMessage(),
                                Toast.LENGTH_SHORT).show());
    }
}
