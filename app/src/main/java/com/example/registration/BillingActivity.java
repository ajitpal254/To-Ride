package com.example.registration;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.AuthFailureError;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.braintreepayments.api.ClientTokenProvider;
import com.braintreepayments.api.DropInClient;
import com.braintreepayments.api.DropInListener;
import com.braintreepayments.api.DropInResult;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class BillingActivity extends AppCompatActivity {

    // shortcut: 10.0.2.2 is the emulator's host loopback over cleartext HTTP; use an HTTPS server before a device/release build
    public final String get_token = "http://10.0.2.2/braintree/main.php";
    public final String send_payment_details = "http://10.0.2.2/braintree/checkout.php";

    DropInClient dropInClient;
    RequestQueue queue;

    Button btnPay;
    EditText etAmount;
    LinearLayout llHolder;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_billing);
        llHolder = findViewById(R.id.llHolder);
        etAmount = findViewById(R.id.etPrice);
        btnPay = findViewById(R.id.btnPay);
        queue = Volley.newRequestQueue(this);

        // DropInClient must be created in onCreate: it registers for activity results.
        // The token is fetched from the server when the client needs it.
        ClientTokenProvider tokenProvider = callback -> queue.add(new StringRequest(Request.Method.GET, get_token,
                callback::onSuccess,
                error -> {
                    Toast.makeText(BillingActivity.this, "Failed to get token: " + error, Toast.LENGTH_LONG).show();
                    callback.onFailure(error);
                }));
        dropInClient = new DropInClient(this, tokenProvider);
        dropInClient.setListener(new DropInListener() {
            @Override
            public void onDropInSuccess(@NonNull DropInResult result) {
                String nonce = result.getPaymentMethodNonce().getString();
                
                sendPaymentDetails(etAmount.getText().toString(), nonce);
            }

            @Override
            public void onDropInFailure(@NonNull Exception error) {
                // the user canceling also arrives here
                Log.d("mylog", "Drop-in failed or canceled: " + error);
            }
        });

        llHolder.setVisibility(View.VISIBLE);
        btnPay.setOnClickListener(v -> {
            if (etAmount.getText().toString().isEmpty()) {
                Toast.makeText(this, "Please enter a valid amount.", Toast.LENGTH_SHORT).show();
            } else {
                dropInClient.launchDropIn();
            }
        });
    }

    @Override
    protected void onStart() {
        String dataIntent = getIntent().getStringExtra("title");
        etAmount.setText(dataIntent);
        Toast.makeText(BillingActivity.this, "Your  Bill " + dataIntent, Toast.LENGTH_SHORT).show();
        super.onStart();
    }

    /** Saves the paid rental so it shows in Trip history. Skipped when the lender or hours are unknown. */
    private void recordTrip(String amount) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String lender = getIntent().getStringExtra("lender");
        int hours = getIntent().getIntExtra("hours", 0);
        if (user == null || lender == null || hours == 0) return;
        try {
            FirebaseDatabase.getInstance().getReference("Trips").push()
                    .setValue(Trips.newTrip(user.getUid(), lender, hours, Double.parseDouble(amount)));
        } catch (NumberFormatException e) {
            Log.d("mylog", "Trip not saved, bad amount: " + amount);
        }
    }

    private void sendPaymentDetails(String amount, String nonce) {
        StringRequest stringRequest = new StringRequest(Request.Method.POST, send_payment_details,
                response -> {
                    boolean ok = response.contains("Successful");
                    Toast.makeText(this, ok ? "Transaction successful" : "Transaction failed", Toast.LENGTH_LONG).show();
                    if (ok) recordTrip(amount);
                },
                error -> Log.d("mylog", "Volley error : " + error)) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("amount", amount);
                params.put("nonce", nonce);
                return params;
            }

            @Override
            public Map<String, String> getHeaders() throws AuthFailureError {
                Map<String, String> headers = new HashMap<>();
                headers.put("Content-Type", "application/x-www-form-urlencoded");
                return headers;
            }
        };
        queue.add(stringRequest);
    }
}
