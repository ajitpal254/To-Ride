package com.example.registration;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;

import java.util.concurrent.TimeUnit;

public class VerifyPhoneNo extends AppCompatActivity {

    private String verificationId;
    private Button verifyButton;
    private EditText codeInput;
    private ProgressBar progressBar;
    private boolean verificationInProgress;
    private boolean verificationFinished;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verify_phone_no);

        verifyButton = findViewById(R.id.vbtn);
        codeInput = findViewById(R.id.verificationcode);
        progressBar = findViewById(R.id.progressBar);
        progressBar.setVisibility(View.GONE);

        String phoneNumber = getIntent().getStringExtra("phone");
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            Toast.makeText(this, "A phone number is required to verify your account.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        verifyButton.setOnClickListener(view -> {
            String code = codeInput.getText().toString().trim();
            if (code.length() != 6) {
                codeInput.setError("Enter the 6-digit verification code");
                codeInput.requestFocus();
                return;
            }
            if (verificationId == null) {
                Toast.makeText(this, "The verification code is not ready. Please wait or request another code.", Toast.LENGTH_LONG).show();
                return;
            }
            verifyButton.setEnabled(false);
            setLoading(true);
            PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);
            linkPhoneCredential(credential);
        });

        sendVerificationCode("+1" + phoneNumber.trim());
    }

    private void sendVerificationCode(String phoneNumber) {
        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(phoneNumber)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onCodeSent(@NonNull String id,
                                           @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        verificationId = id;
                        Toast.makeText(VerifyPhoneNo.this, "Verification code sent.", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
                        // Instant verification can provide a credential without an SMS code.
                        linkPhoneCredential(credential);
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException exception) {
                        setLoading(false);
                        verifyButton.setEnabled(true);
                        Toast.makeText(VerifyPhoneNo.this,
                                "Phone verification failed: " + exception.getLocalizedMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                })
                .build();
        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void linkPhoneCredential(PhoneAuthCredential credential) {
        if (verificationFinished || verificationInProgress) {
            return;
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            setLoading(false);
            verifyButton.setEnabled(true);
            Toast.makeText(this,
                    "Your registration session has expired. Please sign in and try again.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        verificationInProgress = true;
        setLoading(true);
        currentUser.linkWithCredential(credential).addOnCompleteListener(this, task -> {
            verificationInProgress = false;
            if (task.isSuccessful()) {
                verificationFinished = true;
                Intent intent = new Intent(VerifyPhoneNo.this, UserMapsActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else {
                setLoading(false);
                verifyButton.setEnabled(true);
                String message = task.getException() == null
                        ? "Unable to link this phone number."
                        : task.getException().getLocalizedMessage();
                Toast.makeText(VerifyPhoneNo.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        verifyButton.setEnabled(!loading);
    }
}
