package com.example.registration;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

/** Google gives no phone number: asks for it once, then goes to Explore. */
public class CompleteProfile extends AppCompatActivity {

    static boolean validPhone(String phone) {
        return phone != null && phone.matches("\\d{10}");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_complete_profile);
        DatabaseReference profile = FirebaseDatabase.getInstance().getReference("Users/" + user.getUid());
        profile.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.hasChild("phoneNo")) {
                    startActivity(new Intent(CompleteProfile.this, UserMapsActivity.class));
                    finish();
                } else {
                    showForm(user, profile);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showForm(user, profile);
            }
        });
    }

    private void showForm(FirebaseUser user, DatabaseReference profile) {
        EditText name = findViewById(R.id.etName);
        EditText phone = findViewById(R.id.etPhone);
        name.setText(user.getDisplayName());
        findViewById(R.id.form).setVisibility(View.VISIBLE);
        findViewById(R.id.btnContinue).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            String p = phone.getText().toString().trim();
            if (n.isEmpty()) {
                name.setError(getString(R.string.profile_need_name));
                return;
            }
            if (!validPhone(p)) {
                phone.setError(getString(R.string.profile_need_phone));
                return;
            }
            v.setEnabled(false);
            Map<String, Object> fields = new HashMap<>();
            fields.put("name", n);
            fields.put("email", user.getEmail());
            fields.put("phoneNo", p);
            profile.updateChildren(fields)
                    .addOnSuccessListener(this, x -> startActivity(
                            new Intent(this, VerifyPhoneNo.class).putExtra("phone", p)))
                    .addOnFailureListener(this, e -> {
                        v.setEnabled(true);
                        Toast.makeText(this, R.string.profile_save_failed, Toast.LENGTH_LONG).show();
                    });
        });
    }
}
