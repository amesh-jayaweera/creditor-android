package com.example.creditor.ui;

import android.os.Bundle;
import android.view.Menu;
import android.view.View;
import android.widget.TextView;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.util.DatabaseHandler;
import com.example.creditor.util.LoanStatus;

import java.util.List;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

public class SummaryActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private TextView txt_noOfCompletedLoans,txt_noOfOnGoingLoans,txt_totalProfit,txt_totalIncome,txt_totalLoanGiven;
    private DatabaseHandler db;
    private int completed,ongoing;
    private double income,amount,profit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_summary);
        db = new DatabaseHandler(this);
        toolbar = (Toolbar) findViewById(R.id.my_toolbar_summary);
        this.toolbar.setTitle("Summary");
        this.toolbar.setTitleTextAppearance(this,R.style.ActionBarTitle);
        // Setting toolbar as the ActionBar with setSupportActionBar() call
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        completed = 0;
        ongoing = 0;
        income = 0.0;
        profit = 0.0;
        amount = 0.0;
        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                db.close();
                finish();
            }
        });

        txt_noOfCompletedLoans = findViewById(R.id.txt_no_of_completed_loans);
        txt_noOfOnGoingLoans = findViewById(R.id.txt_no_of_on_going_loans);
        txt_totalLoanGiven = findViewById(R.id.txt_total_loan_given_amount);
        txt_totalIncome = findViewById(R.id.txt_total_income);
        txt_totalProfit = findViewById(R.id.txt_total_profit);
        setData();
    }

    void setData(){
        List<Loan> loans = db.getLoansByStatus(LoanStatus.PERIOD_OVER);
        loans.addAll(db.getLoansByStatus(LoanStatus.ON_GOING));
        loans.addAll(db.getLoansByStatus(LoanStatus.COMPLETED));

        for (Loan loan : loans){
            if(loan.getStatus().name().equals(LoanStatus.PERIOD_OVER.name()) || loan.getStatus().name().equals(LoanStatus.ON_GOING.name())){
                ongoing++;
            }else{
                completed++;
            }
            amount += loan.getLoanAmount();

            double temp = loan.getLoanAmount() * (100 + loan.getInterestRate()) / 100.0;

            if(loan.getStatus().name().equals(LoanStatus.COMPLETED.name())){
                income += loan.getLoanAmount();
                profit += (temp - loan.getLoanAmount());
            }else{
                if(temp >= loan.getPaidAmount()){
                    income += loan.getPaidAmount();
                }else {
                    income += loan.getLoanAmount();
                    profit += (temp - loan.getLoanAmount());
                }
            }
        }

        txt_noOfOnGoingLoans.setText(Integer.toString(ongoing));
        txt_noOfCompletedLoans.setText(Integer.toString(completed));
        txt_totalLoanGiven.setText("LKR " + String.format("%.2f",amount));
        txt_totalIncome.setText("LKR " + String.format("%.2f",income));
        txt_totalProfit.setText("LKR " + String.format("%.2f",profit));
    }

    @Override
    public void onBackPressed() {
        db.close();
        finish();
    }
}
