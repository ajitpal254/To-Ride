package com.example.registration;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserInfo;

public class Login extends AppCompatActivity {

    Button btn,btnlog;
    EditText txtemail , txtpassword;
    FirebaseAuth firebaseAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        firebaseAuth = FirebaseAuth.getInstance();
        if (firebaseAuth.getCurrentUser() != null) { // still signed in from last time
            enter();
            return;
        }
        setContentView(R.layout.activity_login);
        btnlog=findViewById(R.id.btnlogin);
        btn=findViewById(R.id.btnsup);
        txtemail=findViewById(R.id.emailtxt);
        txtpassword=findViewById(R.id.passtxt);

        findViewById(R.id.btnGoogle).setOnClickListener(v -> signInWithGoogle(v));

        findViewById(R.id.btnForgot).setOnClickListener(v -> resetPassword());

        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(Login.this, Register.class);
                startActivity(i);
            }
        });

        btnlog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String email = txtemail.getText().toString().trim();
                Toast.makeText(Login.this, "Welcome "+email, Toast.LENGTH_SHORT).show();
                String password = txtpassword.getText().toString().trim();
                if (email.isEmpty() || password.isEmpty()) { // Firebase throws on empty credentials
                    Toast.makeText(Login.this, "Enter email and password", Toast.LENGTH_SHORT).show();
                    return;
                }

                firebaseAuth.signInWithEmailAndPassword(email,password).addOnCompleteListener(Login.this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        if (task.isSuccessful()) {
                            // Sign in success, update UI with the signed-in user's information
                            startActivity( new Intent( getApplicationContext(),UserMapsActivity.class ) );
                            finish(); // signed in: Back must not return to Login

                        } else {
                            // If sign in fails, display a message to the user.
                            Toast.makeText( Login.this , "login failed " , Toast.LENGTH_SHORT ).show();

                        }
                    }
                });
            }
        } );
    }

    private void resetPassword() {
        String email = txtemail.getText().toString().trim();
        if (email.isEmpty()) {
            Toast.makeText(this, R.string.forgot_need_email, Toast.LENGTH_SHORT).show();
            return;
        }
        // Same message whether or not the account exists, so emails cannot be probed.
        firebaseAuth.sendPasswordResetEmail(email).addOnCompleteListener(this, task -> {
            boolean ok = task.isSuccessful() || task.getException() instanceof FirebaseAuthInvalidUserException;
            Toast.makeText(this, ok ? R.string.forgot_sent : R.string.forgot_failed, Toast.LENGTH_LONG).show();
        });
    }

    /** Google accounts go through CompleteProfile, which passes straight on when a phone number is saved. */
    private void enter() {
        boolean google = false;
        for (UserInfo info : firebaseAuth.getCurrentUser().getProviderData()) {
            google |= GoogleAuthProvider.PROVIDER_ID.equals(info.getProviderId());
        }
        startActivity(new Intent(this, google ? CompleteProfile.class : UserMapsActivity.class));
        finish();
    }

    private void signInWithGoogle(View button) {
        button.setEnabled(false);
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(getString(R.string.default_web_client_id)).build())
                .build();
        CredentialManager.create(this).getCredentialAsync(this, request, null, ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        Credential credential = response.getCredential();
                        if (!(credential instanceof CustomCredential)
                                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            googleFailed(button);
                            return;
                        }
                        String token = GoogleIdTokenCredential.createFrom(((CustomCredential) credential).getData()).getIdToken();
                        firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                                .addOnSuccessListener(Login.this, result -> enter())
                                .addOnFailureListener(Login.this, e -> googleFailed(button));
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) button.setEnabled(true);
                        else googleFailed(button);
                    }
                });
    }

    private void googleFailed(View button) {
        button.setEnabled(true);
        Toast.makeText(this, R.string.google_failed, Toast.LENGTH_LONG).show();
    }
}

