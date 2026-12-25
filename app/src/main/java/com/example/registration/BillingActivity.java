package com.example.registration;

import android.content.Intent;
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
import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.braintreepayments.api.ClientTokenProvider;
import com.braintreepayments.api.DropInClient;
import com.braintreepayments.api.DropInListener;
import com.braintreepayments.api.DropInRequest;
import com.braintreepayments.api.DropInResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Pays for a rental. The server prices it from the hours, charges Braintree and records the trip,
 * so the amount shown here is display only and never sent.
 */
public class BillingActivity extends AppCompatActivity {

    DropInClient dropInClient;
    RequestQueue queue;

    Button btnPay;
    EditText etAmount;
    LinearLayout llHolder;

    private int hours;
    private String lender;
    private String requestId; // same for every attempt from this screen, so the server charges once

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_billing);
        requestId = savedInstanceState != null ? savedInstanceState.getString("requestId") : null;
        if (requestId == null) requestId = UUID.randomUUID().toString();
        llHolder = findViewById(R.id.llHolder);
        etAmount = findViewById(R.id.etPrice);
        btnPay = findViewById(R.id.btnPay);

        hours = getIntent().getIntExtra("hours", 0);
        lender = getIntent().getStringExtra("lender");
        if (hours == 0 || lender == null || !serverConfigured()) {
            Toast.makeText(this, R.string.pay_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        etAmount.setEnabled(false);
        queue = Volley.newRequestQueue(this);

        // DropInClient must be created in onCreate: it registers for activity results.
        // The Braintree client token comes from our server, which needs the user's Firebase ID token.
        ClientTokenProvider tokenProvider = callback -> withIdToken(idToken ->
                        queue.add(new StringRequest(Request.Method.GET, BuildConfig.PAYMENT_BASE_URL + "/token",
                                callback::onSuccess,
                                error -> {
                                    Toast.makeText(this, R.string.pay_token_failed, Toast.LENGTH_LONG).show();
                                    callback.onFailure(error);
                                }) {
                            @Override
                            public Map<String, String> getHeaders() {
                                return bearer(idToken);
                            }
                        }),
                () -> callback.onFailure(new Exception("not signed in")));
        dropInClient = new DropInClient(this, tokenProvider);
        dropInClient.setListener(new DropInListener() {
            @Override
            public void onDropInSuccess(@NonNull DropInResult result) {
                checkout(result.getPaymentMethodNonce().getString());
            }

            @Override
            public void onDropInFailure(@NonNull Exception error) {
                // the user canceling also arrives here
                Log.d("mylog", "Drop-in failed or canceled: " + error);
            }
        });

        llHolder.setVisibility(View.VISIBLE);
        btnPay.setOnClickListener(v -> dropInClient.launchDropIn(new DropInRequest()));
    }

    /** Release builds must use HTTPS; debug may use the emulator's cleartext loopback. */
    private static boolean serverConfigured() {
        String url = BuildConfig.PAYMENT_BASE_URL;
        return !url.isEmpty() && (BuildConfig.DEBUG || url.startsWith("https://"));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("requestId", requestId);
    }

    @Override
    protected void onStart() {
        String dataIntent = getIntent().getStringExtra("title");
        if (etAmount != null) etAmount.setText(dataIntent);
        super.onStart();
    }

    /** Volley's default resends after 2.5 s; a payment must be sent once and given time. */
    private static <T> Request<T> noRetry(Request<T> request) {
        request.setRetryPolicy(new DefaultRetryPolicy(30_000, 0, 1f));
        return request;
    }

    private static Map<String, String> bearer(String idToken) {
        Map<String, String> h = new HashMap<>();
        h.put("Authorization", "Bearer " + idToken);
        return h;
    }

    private void withIdToken(Consumer<String> then, Runnable notSignedIn) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            notSignedIn.run();
            return;
        }
        user.getIdToken(false)
                .addOnSuccessListener(r -> then.accept(r.getToken()))
                .addOnFailureListener(e -> notSignedIn.run());
    }

    private void checkout(String nonce) {
        JSONObject body = new JSONObject();
        try {
            body.put("nonce", nonce);
            body.put("hours", hours);
            body.put("lender", lender);
            body.put("requestId", requestId);
        } catch (JSONException e) {
            return;
        }
        btnPay.setEnabled(false); // no double charge while a request is in flight
        withIdToken(idToken -> queue.add(noRetry(new JsonObjectRequest(Request.Method.POST,
                BuildConfig.PAYMENT_BASE_URL + "/checkout", body,
                response -> {
                    Toast.makeText(this, R.string.pay_success, Toast.LENGTH_LONG).show();
                    startActivities(new Intent[]{
                            new Intent(this, UserMapsActivity.class)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                            new Intent(this, BookingConfirmed.class).putExtra("hours", hours)
                                    .putExtra("amount", getIntent().getStringExtra("title"))});
                    finish();
                },
                error -> {
                    btnPay.setEnabled(true);
                    int code = error.networkResponse != null ? error.networkResponse.statusCode : 0;
                    Log.d("mylog", "Checkout error " + code + ": " + error);
                    Toast.makeText(this, code == 402 ? R.string.pay_declined
                            : code == 409 ? R.string.pay_booked : R.string.pay_failed, Toast.LENGTH_LONG).show();
                }) {
            @Override
            public Map<String, String> getHeaders() throws AuthFailureError {
                return bearer(idToken);
            }
        })), () -> {
            btnPay.setEnabled(true);
            Toast.makeText(this, R.string.pay_failed, Toast.LENGTH_LONG).show();
        });
    }
}
