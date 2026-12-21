package com.example.registration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.squareup.picasso.Picasso;

public class Register extends AppCompatActivity {
    private ActivityResultLauncher<String> pickImage;


    ImageView img;
    TextView fullname,email,phone,verifying;
    FirebaseAuth fauth;
    FirebaseStorage fstore;
    String userId;
    Button changeProfileImage,btn2,button3;
    FirebaseUser user;
    FirebaseAuth firebaseAuth;
    private static final int GALLERY_INTENT_CODE = 1023;
    FirebaseDatabase rootnode;
    DatabaseReference reference;
    public StorageReference storageReference;
    EditText regName,regUsername,regEmail,regPhoneNo,regPassword;
    public String userID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickImage = registerForActivityResult(new ActivityResultContracts.GetContent(), imageUri -> {
            if (imageUri != null) {
                img.setImageURI(imageUri);
                uploadImageToFirebase(imageUri);
            }
        });
        setContentView(R.layout.activity_register);

        img=findViewById(R.id.img);
        changeProfileImage=findViewById(R.id.passtxt);
         btn2=findViewById(R.id.btn2);
        button3=findViewById(R.id.button3);
        fauth = FirebaseAuth.getInstance();
        fstore = FirebaseStorage.getInstance();
        storageReference =FirebaseStorage.getInstance().getReference();

          regName =findViewById(R.id.reg_name);
          regEmail =findViewById(R.id.reg_email);
          regPassword =findViewById(R.id.reg_password);
          regPhoneNo =findViewById(R.id.reg_phoneNo);

        firebaseAuth = FirebaseAuth.getInstance();

button3.setOnClickListener(new View.OnClickListener() {
    @Override
    public void onClick(View view) {
        Intent i=new Intent(Register.this,UserProfile.class);
        startActivity(i);
    }
});

        changeProfileImage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                pickImage.launch("image/*");
            }
        });

        btn2.setOnClickListener(view -> {
            final String name = regName.getText().toString().trim();
            final String email = regEmail.getText().toString().trim();
            final String phone = regPhoneNo.getText().toString().trim();
            String password = regPassword.getText().toString();

            if (name.isEmpty()) {
                regName.setError("please enter your name");
                regName.requestFocus();
                return;
            }
            if (email.isEmpty()) {
                regEmail.setError("please enter your email id");
                regEmail.requestFocus();
                return;
            }
            if (password.isEmpty()) {
                regPassword.setError("please enter your password");
                regPassword.requestFocus();
                return;
            }

            fauth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(Register.this, task -> {
                if (!task.isSuccessful()) {
                    Toast.makeText(Register.this, task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    return;
                }
                // password is not stored in the database; Firebase Auth holds it
                // only the fields database.rules.json accepts (no password, no coordinates)
                java.util.Map<String, Object> helperClass = new java.util.HashMap<>();
                helperClass.put("name", name);
                helperClass.put("email", email);
                helperClass.put("phoneNo", phone);
                FirebaseDatabase.getInstance().getReference("Users")
                        .child(fauth.getCurrentUser().getUid()).setValue(helperClass);
                Toast.makeText(Register.this, "Registered Succesfully..", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(getApplicationContext(), VerifyPhoneNo.class).putExtra("phone", phone));
            });
        });
    }

    private void uploadImageToFirebase(Uri imageUri) {  // uploading image to firebase with picasso library
        if (fauth.getCurrentUser() == null) {
            Toast.makeText(this, "Sign up first, then upload a photo", Toast.LENGTH_SHORT).show();
            return;
        }
        final StorageReference fileRef = storageReference.child("users/"+fauth.getCurrentUser().getUid()+"/profile.jpg");
        fileRef.putFile(imageUri).addOnSuccessListener(new OnSuccessListener<UploadTask.TaskSnapshot>() {
            @Override
            public void onSuccess(UploadTask.TaskSnapshot taskSnapshot) {
                fileRef.getDownloadUrl().addOnSuccessListener(new OnSuccessListener<Uri>() {
                    @Override
                    public void onSuccess(Uri uri) {
                        Picasso.get().load(uri).into(img); // using picasso library code to upload add dependency for picasso from internet
                        Toast.makeText(Register.this, "Image Uploaded", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).addOnFailureListener(new OnFailureListener() {
            @Override
            public void onFailure(@NonNull Exception e) {
                Toast.makeText(Register.this, "Failed", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
