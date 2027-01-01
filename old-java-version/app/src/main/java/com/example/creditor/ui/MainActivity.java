package com.example.creditor.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.View;
import com.example.creditor.R;

import java.io.IOException;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.cardview.widget.CardView;

public class MainActivity extends AppCompatActivity {

    private androidx.appcompat.widget.Toolbar toolbar;
    private CardView cardViewOnGoingLoans,cardViewCompletedLoans,cardViewAddNewLoan,cardViewSummary;

    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        this.toolbar = (Toolbar) findViewById(R.id.my_toolbar_home);
        this.toolbar.setTitle("Creditor");
        this.toolbar.setTitleTextAppearance(this,R.style.ActionBarTitle);

        // Setting toolbar as the ActionBar with setSupportActionBar() call
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayShowHomeEnabled(true);



        this.cardViewOnGoingLoans = (CardView) findViewById(R.id.cardView_onGoingLoans);
        this.cardViewCompletedLoans = (CardView) findViewById(R.id.cardView_completedLoans);
        this.cardViewAddNewLoan = (CardView) findViewById(R.id.cardView_addNewLoan);
        this.cardViewSummary = (CardView) findViewById(R.id.cardView_summary);

        this.cardViewOnGoingLoans.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this,OnGoingLoansActivity.class);
                startActivity(intent);
            }
        });

        this.cardViewCompletedLoans.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this,CompletedLoansActivity.class);
                startActivity(intent);
            }
        });

        this.cardViewAddNewLoan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this,AddNewLoanActivity.class);
                startActivity(intent);
            }
        });

        this.cardViewSummary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSummary();
            }
        });

    }

    private void openSummary(){
        Intent intent = new Intent(this,SummaryActivity.class);
        startActivity(intent);
    }

    private boolean isConnected() throws InterruptedException, IOException {
        final String command = "ping -c 1 google.com";
        return Runtime.getRuntime().exec(command).waitFor() == 0;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.home, menu);
        return true;
    }

}
