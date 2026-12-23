package com.example.registration;

import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

public class DashBoard extends AppCompatActivity {

    Button lend,rent,user,history,sos;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dash_board);
        PushService.register(this);
        // The system asks once and then remembers the answer
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) {
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {})
                    .launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        user = findViewById(R.id.user);
        lend=findViewById(R.id.lend);
        rent=findViewById(R.id.rent);
        history=findViewById(R.id.history);
        sos=findViewById(R.id.sos);
        sos.setOnClickListener(view -> startActivity(new Intent(DashBoard.this, SosActivity.class)));
        history.setOnClickListener(view -> startActivity(new Intent(DashBoard.this, TripHistory.class)));

    lend.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            Intent i = new Intent(DashBoard.this, LenderMaps.class);
            startActivity(i);
        }
    });

    rent.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            Intent i = new Intent(DashBoard.this, UserMapsActivity.class);
            startActivity(i);
        }
    });
    user.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            Intent i = new Intent(DashBoard.this,UserProfile.class);
            startActivity(i);
        }
    });
    }


}