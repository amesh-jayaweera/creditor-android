package com.example.creditor.ui;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.util.DatabaseHandler;
import com.example.creditor.util.InstallmentPeriod;
import com.example.creditor.util.LoanStatus;
import com.example.creditor.util.Validator;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

public class LoanDetailsActivity extends AppCompatActivity {

    private EditText et_name,et_tel,et_address;
    private TextView et_loanGivenDate,et_loanAmount,et_intRate,et_remainNoOfInstallments,et_instPeriod,et_totalNoOfInstallments,et_installmentPerWeek,et_paid,et_et_due,et_total,et_nextInstallmentDate,et_nextInstallment,et_message,et_instPerWeekText;
    private Button btn_delete,btn_update;
    private ImageView btn_edit,btn_call;
    private Loan loan;
    private DatabaseHandler db;
    private static final SimpleDateFormat SIMPLE_DATE_FORMAT = new SimpleDateFormat("E, dd MMM yyyy");
    private RelativeLayout relativeLayout;
    private Toolbar toolbar;
    private ProgressDialog progress;
    private boolean isUpdated;
    private static final int TIME_OUT = 1000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loan_details);

        toolbar = (Toolbar) findViewById(R.id.my_toolbar_loan_details);
        this.toolbar.setTitle("Loan Details");
        this.toolbar.setTitleTextAppearance(this,R.style.ActionBarTitle);
        // Setting toolbar as the ActionBar with setSupportActionBar() call
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);


        this.toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if(isUpdated){
                    OnGoingLoansActivity.activity.finish();
                    Intent intent = new Intent(LoanDetailsActivity.this,OnGoingLoansActivity.class);
                    startActivity(intent);
                    finish();
                }else{
                    LoanDetailsActivity.super.onBackPressed();
                }
            }
        });

        this.isUpdated = false;

        this.et_name = findViewById(R.id.txt_name_loan_details);
        this.et_tel = findViewById(R.id.txt_tel_loan_details);
        this.et_address = findViewById(R.id.txt_address__loan_details);
        this.et_loanGivenDate = findViewById(R.id.txt_loan_given_date_loan_details);
        this.et_loanAmount = findViewById(R.id.txt_loan_amount_loan_details);
        this.et_intRate = findViewById(R.id.txt_loan_interest_rate_loan_details);
        this.et_instPeriod = findViewById(R.id.txt_loan_installment_period_loan_details);
        this.et_totalNoOfInstallments = findViewById(R.id.txt_no_of_installments_loan_details);
        this.et_installmentPerWeek = findViewById(R.id.txt_installment_per_week_loan_details);
        this.et_instPerWeekText = findViewById(R.id.txt_installment_per_week_loan_details_txt);

        this.et_paid = findViewById(R.id.txt_paid_loan_details);
        this.et_et_due = findViewById(R.id.txt_due_loan_details);
        this.et_total = findViewById(R.id.txt_total_loan_details);

        this.et_nextInstallmentDate = findViewById(R.id.txt_next_installment_date_loan_details);
        this.et_nextInstallment = findViewById(R.id.txt_next_installment_loan_details);
        this.et_message = findViewById(R.id.txt_message_loan_details);

        this.btn_update = findViewById(R.id.btn_update_loan_details);
        this.btn_delete = findViewById(R.id.btn_delete_loan_details);
        this.btn_edit = findViewById(R.id.btn_edit_loan_details);
        this.btn_call = findViewById(R.id.img_get_call_loan_details);
        this.relativeLayout = findViewById(R.id.relative_layout_loan_details);
        this.et_remainNoOfInstallments = findViewById(R.id.txt_remain_no_of_installments_loan_details);

        this.db = new DatabaseHandler(this);
        int id = getIntent().getIntExtra("ID",0);
        if(id != 0){
            this.loan = this.db.getLoanByID(id);
        }else{
            super.onBackPressed();
        }


        enableFields(false);
        setData();

        this.btn_update.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                update();
            }
        });


        this.btn_delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                delete();
            }
        });


        this.btn_call.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                call();
            }
        });

        this.btn_edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                enableFields(true);
            }
        });
    }

    void setData(){

        et_name.setText(loan.getName());
        et_tel.setText(loan.getTelephoneNumber());
        et_address.setText(loan.getAddress());
        et_loanGivenDate.setText(SIMPLE_DATE_FORMAT.format(loan.getLoanGivenDate()));

        et_loanAmount.setText("LKR " + String.format("%.2f",loan.getLoanAmount()));
        et_intRate.setText(String.format("%.2f",loan.getInterestRate()));
        et_instPeriod.setText(loan.getInstallmentPeriod().name());

        if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.DAILY)){
            et_instPerWeekText.setText(getString(R.string.installment_per_daily));
        }
        else if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY)){
            et_instPerWeekText.setText(getString(R.string.installment_per_week));
        }else{
            et_instPerWeekText.setText(getString(R.string.installment_per_month));
        }

        et_totalNoOfInstallments.setText(" " + Integer.toString(loan.getNoOfInstallments()));
        et_installmentPerWeek.setText(" LKR " +String.format("%.2f",loan.getInstallment()));

        et_paid.setText("LKR " +String.format("%.2f",loan.getPaidAmount()));
        et_et_due.setText("LKR " +String.format("%.2f",((loan.getLoanAmount() * (100 + loan.getInterestRate())/100.0)-loan.getPaidAmount())));
        et_total.setText("LKR " +String.format("%.2f",(loan.getLoanAmount() * (100 + loan.getInterestRate())/100.0)));



        if(!loan.getStatus().name().equals(LoanStatus.PERIOD_OVER.name())){
            et_nextInstallment.setText(" LKR " +String.format("%.2f",loan.getNextInstallment()));
            et_nextInstallmentDate.setText(" "  + SIMPLE_DATE_FORMAT.format(loan.getNextInstallmentDate()));

            et_remainNoOfInstallments.setText(" " + Integer.toString(loan.getNoOfInstallments()- (loan.getNoOfInstallmentsDid()+loan.getNoOfMissingInstallments())));
            if(loan.getNoOfMissingInstallments() > 0)
               et_message.setText(loan.getNoOfMissingInstallments() + " missed installments!");
        }else{
            et_nextInstallment.setText(" - ");
            et_nextInstallmentDate.setText(" - ");
            et_remainNoOfInstallments.setText(" 0 ");
            et_message.setText("Installment Period is Over!");
        }
    }

    void update(){
        boolean flag = true;
        if(et_name.getText().toString().isEmpty()){
            flag = false;
            et_name.setError("Name is required!");
        }else{
            if(et_name.getText().toString().length() > 30){
                flag = false;
                et_name.setError("Maximum 30 characters!");
            }
        }

        if(et_tel.getText().toString().isEmpty()){
            flag = false;
            et_tel.setError("Telephone Number is required!");
        }else {
            if(!Validator.isContactNumber(et_tel.getText().toString())) {
                flag = false;
                et_tel.setError("Invalid Telephone Number!");
            }
        }if(et_address.getText().toString().isEmpty()){
            flag = false;
                et_address.setError("Address is required!");
        }else if(et_address.getText().toString().length() > 40){
            flag = false;
            et_address.setText("Maximum 40 characters!");
        }

        if(flag){
            enableFields(false);
            if(this.db.updateDebtorDetails(loan.getId(),et_name.getText().toString(),et_tel.getText().toString(),et_address.getText().toString()) != 0){
                loan.setName(et_name.getText().toString());
                loan.setTelephoneNumber(et_tel.getText().toString());
                loan.setAddress(et_address.getText().toString());
                et_name.setText(loan.getName());
                et_tel.setText(loan.getTelephoneNumber());
                et_address.setText(loan.getAddress());
                isUpdated = true;
                Snackbar.make(relativeLayout,"Updated Successfully!",Snackbar.LENGTH_LONG).show();
            }else{
                isUpdated = false;
                et_name.setText(loan.getName());
                et_tel.setText(loan.getTelephoneNumber());
                et_address.setText(loan.getAddress());
                Snackbar.make(relativeLayout,"Cannot Update,Try again!",Snackbar.LENGTH_LONG).show();
            }
        }else{
            isUpdated = false;
            et_name.setText(loan.getName());
            et_tel.setText(loan.getTelephoneNumber());
            et_address.setText(loan.getAddress());
        }
    }

    @Override
    public void onBackPressed() {
        if(isUpdated){
            OnGoingLoansActivity.activity.finish();
            db.close();
            Intent intent = new Intent(this,OnGoingLoansActivity.class);
            startActivity(intent);
            finish();
        }else{
            db.close();
            super.onBackPressed();
        }
    }

    void delete(){
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Warning Message");
        builder.setMessage("Are you sure you want to permanently delete?")
                .setPositiveButton("CANCEL", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("YES", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {

                        dialog.dismiss();
                        progress = new ProgressDialog(LoanDetailsActivity.this);
                        progress.setTitle(getString(R.string.deleting));
                        progress.setMessage(getString(R.string.deleting_msg));
                        progress.setProgressStyle(ProgressDialog.STYLE_SPINNER);
                        progress.setIndeterminate(true);
                        progress.show();

                        new Handler().postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                progress.dismiss();
                                finish();
                            }
                        }, TIME_OUT);
                        db.deleteLoan(loan.getId());
                        OnGoingLoansActivity.activity.finish();
                        db.close();
                        Intent intent = new Intent(LoanDetailsActivity.this,OnGoingLoansActivity.class);
                        startActivity(intent);
                        finish();
                        progress.dismiss();
                    }
                });
        builder.create().show();
    }

    void call(){
        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.setData(Uri.parse("tel:"+loan.getTelephoneNumber().trim()));
        startActivity(intent);
    }



    void enableFields(boolean status){
        et_name.setEnabled(status);
        et_address.setEnabled(status);
        et_tel.setEnabled(status);
        btn_update.setEnabled(status);
        if(status){
            et_name.getBackground().setColorFilter(getResources().getColor(R.color.red),
                    PorterDuff.Mode.SRC_ATOP);
            et_name.setSelected(true);
            et_tel.getBackground().setColorFilter(getResources().getColor(R.color.red),
                    PorterDuff.Mode.SRC_ATOP);
            et_address.getBackground().setColorFilter(getResources().getColor(R.color.red),
                    PorterDuff.Mode.SRC_ATOP);
        }else {
            et_name.getBackground().setColorFilter(getResources().getColor(R.color.colorWhite),
                    PorterDuff.Mode.SRC_ATOP);
            et_tel.getBackground().setColorFilter(getResources().getColor(R.color.colorWhite),
                    PorterDuff.Mode.SRC_ATOP);
            et_address.getBackground().setColorFilter(getResources().getColor(R.color.colorWhite),
                    PorterDuff.Mode.SRC_ATOP);
        }
    }
}
