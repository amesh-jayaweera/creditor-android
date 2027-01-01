package com.example.creditor.ui;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.ProgressDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.telephony.SmsManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RelativeLayout;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.util.AllowSendNotificationMessagesStatus;
import com.example.creditor.util.DatabaseHandler;
import com.example.creditor.util.InstallmentPeriod;
import com.example.creditor.util.LoanStatus;
import com.example.creditor.util.Validator;
import com.google.android.material.snackbar.Snackbar;
import com.google.gson.Gson;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

public class AddNewLoanActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private final static String TAG = "AddNewLoanActivity";
    private EditText et_name,et_telephoneNumber,et_address,et_loanAmount,et_interestRate,et_no_of_installments,et_date;
    private RadioGroup rg_interestRatePeriod,rg_allowSendNotificationMessages;
    private RadioButton rb_daily,rb_weekly,rb_monthly,rb_yes,rb_no;
    private Button btn_save;
    private SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
    private RelativeLayout relativeLayout;
    private Calendar mCalendar;
    private Activity mActivity;
    private DatabaseHandler db;
    private ProgressDialog progress;
    private static final int TIME_OUT = 1000;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_loan_activity);

        toolbar = (Toolbar) findViewById(R.id.my_toolbar_add_new_loan);
        this.toolbar.setTitle("Add New Loan");
        this.toolbar.setTitleTextAppearance(this,R.style.ActionBarTitle);
        // Setting toolbar as the ActionBar with setSupportActionBar() call
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                db.close();
                finish();
            }
        });

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.SEND_SMS}, 123);
        } else {
            System.out.println("Permission Granted!");
        }

        this.mActivity = this;
        this.relativeLayout = findViewById(R.id.relative_layout_add_new_loan);
        this.et_name = findViewById(R.id.txt_debtor_name);
        this.et_telephoneNumber = findViewById(R.id.txt_debtor_contact_number);
        this.et_address = findViewById(R.id.txt_debtor_address);
        this.et_loanAmount = findViewById(R.id.txt_loan_amount);
        this.et_interestRate = findViewById(R.id.txt_interest);
        this.et_no_of_installments = findViewById(R.id.txt_no_of_installments);
        this.et_date = findViewById(R.id.txt_loan_given_date);
        this.rg_interestRatePeriod = findViewById(R.id.rg_interest_rate_period);
        this.rg_allowSendNotificationMessages = findViewById(R.id.rg_allow_send_notification_messages);
        this.rb_weekly = findViewById(R.id.rb_weekly);
        this.rb_monthly = findViewById(R.id.rb_monthly);
        this.rb_yes = findViewById(R.id.rb_yes);
        this.rb_no = findViewById(R.id.rb_no);
        this.btn_save = findViewById(R.id.btn_add_new_loan);
        this.rb_daily = findViewById(R.id.rb_daily);

        this.rb_weekly.setChecked(true);
        this.rb_yes.setChecked(true);

        this.et_date.setText(format.format(Calendar.getInstance().getTime()));

        this.db = new DatabaseHandler(this);

        this.btn_save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addNewLoan();
            }
        });

        this.et_date.setOnClickListener(textListener);

        this.et_name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_name.getText().toString().isEmpty()){
                    et_name.setError("Name is required!");
                }else{
                    if(et_name.getText().toString().length() > 40){
                        et_name.setError("Maximum 30 characters!");
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });

        this.et_address.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_address.getText().toString().isEmpty()){
                    et_address.setError("Address is required!");
                }else{
                    if(et_address.getText().toString().length() > 40){
                        et_address.setError("Maximum 40 characters!");
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });


        this.et_telephoneNumber.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_telephoneNumber.getText().toString().isEmpty()){
                    et_telephoneNumber.setError("Telephone Number is required!");
                }else{
                    if(!Validator.isContactNumber(et_telephoneNumber.getText().toString())) {
                        et_telephoneNumber.setError("Invalid Telephone Number!");
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });


        this.et_loanAmount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_loanAmount.getText().toString().isEmpty()){
                    et_loanAmount.setError("Loan Amount is required!");
                }
                else{
                    if(!Validator.isFloat(et_loanAmount.getText().toString())){
                        et_loanAmount.setError("Invalid Amount!");
                    }else{
                        if(Double.parseDouble(et_loanAmount.getText().toString()) > 10000000.0){
                          et_loanAmount.setText("Maximum amount is 10000000");
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });

        this.et_interestRate.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_interestRate.getText().toString().isEmpty()){
                    et_interestRate.setError("Interest Rate is required!");
                }
                else{
                    if(!Validator.isFloat(et_interestRate.getText().toString())){
                        et_interestRate.setError("Invalid Interest Rate!");
                    }else {
                        if(Double.parseDouble(et_interestRate.getText().toString()) > 100000.0){
                            et_interestRate.setText("Maximum is 100000");
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });

        this.et_no_of_installments.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_no_of_installments.getText().toString().isEmpty()){
                    et_no_of_installments.setError("No of Installments is required!");
                }else{
                    if(!Validator.isNumber(et_no_of_installments.getText().toString())){
                        et_no_of_installments.setError("Invalid Input!");
                    }else{
                        if(Integer.parseInt(et_no_of_installments.getText().toString()) > 100000){
                            System.out.println("Maximum is 100000");
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });

        this.et_date.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_date.getText().toString().isEmpty()){
                    et_date.setError("Date is required");
                }else{
                    if(!Validator.isDate(et_date.getText().toString())){
                        et_date.setError("Invalid Date Format!");
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });

    }

    private void addNewLoan() {

        boolean flag = true;
        if(et_name.getText().toString().isEmpty()){
            flag = false;
            et_name.setError("Name is required!");
        }else{
            if(et_name.getText().toString().length() > 40){
                flag = false;
                et_name.setError("Maximum 30 characters!");
            }
        }
        if(et_loanAmount.getText().toString().isEmpty()){
            flag = false;
            et_loanAmount.setError("Loan Amount is required!");
        }
        else{
            if(!Validator.isFloat(et_loanAmount.getText().toString())){
                flag = false;
                et_loanAmount.setError("Invalid Amount!");
            }else if(Double.parseDouble(et_loanAmount.getText().toString()) > 10000000.0){
                flag = false;
                et_loanAmount.setText("Maximum amount is 10000000");
            }
        }
        if(et_interestRate.getText().toString().isEmpty()){
            flag = false;
            et_interestRate.setError("Interest Rate is required!");
        }
        else{
            if(!Validator.isFloat(et_interestRate.getText().toString())){
                flag = false;
                et_interestRate.setError("Invalid Interest Rate!");
            }else if(Double.parseDouble(et_interestRate.getText().toString()) > 100000.0){
                flag = false;
                et_interestRate.setText("Maximum is 100000");
            }
        }
        if(et_no_of_installments.getText().toString().isEmpty()){
            flag = false;
            et_no_of_installments.setError("No of Installments is required!");
        }else{
            if(!Validator.isNumber(et_no_of_installments.getText().toString())){
                flag = false;
                et_no_of_installments.setError("Invalid Input!");
            }else if(Integer.parseInt(et_no_of_installments.getText().toString()) > 100000){
                flag = false;
                System.out.println("Maximum is 100000");
            }
        }

        if(et_date.getText().toString().isEmpty()){
            flag = false;
            et_date.setError("Date is required");
        }else{
            if(!Validator.isDate(et_date.getText().toString())){
                flag = false;
                et_date.setError("Invalid Date Format!");
            }
        }

        if(et_telephoneNumber.getText().toString().isEmpty()){
            flag = false;
            et_telephoneNumber.setError("Telephone Number is required!");
        }else{
            if(!Validator.isContactNumber(et_telephoneNumber.getText().toString())) {
                flag = false;
                et_telephoneNumber.setError("Invalid Telephone Number!");
            }
        }

        if(et_address.getText().toString().isEmpty()){
            flag = false;
            et_address.setError("Address is required!");
        }else{
            if(et_address.getText().toString().length() > 40){
                flag = false;
                et_address.setError("Maximum 40 characters!");
            }
        }

        if(flag){

            try{
                final Loan loan = new Loan();
                loan.setName(et_name.getText().toString());
                loan.setAddress(et_address.getText().toString());
                loan.setTelephoneNumber(et_telephoneNumber.getText().toString());
                loan.setLoanAmount(Integer.parseInt(et_loanAmount.getText().toString()));
                loan.setInterestRate(Integer.parseInt(et_interestRate.getText().toString()));
                loan.setNoOfInstallments(Integer.parseInt(et_no_of_installments.getText().toString()));
                loan.setLoanGivenDate(format.parse(et_date.getText().toString()));

                if(rb_daily.isChecked()){
                    loan.setInstallmentPeriod(InstallmentPeriod.DAILY);
                }
                else if(rb_weekly.isChecked()){
                    loan.setInstallmentPeriod(InstallmentPeriod.WEEKLY);
                }else{
                    loan.setInstallmentPeriod(InstallmentPeriod.MONTHLY);
                }

                if(rb_yes.isChecked()){
                    loan.setAllowSendNotificationMessages(AllowSendNotificationMessagesStatus.YES);
                }else{
                    loan.setAllowSendNotificationMessages(AllowSendNotificationMessagesStatus.NO);
                }
                loan.setStatus(LoanStatus.ON_GOING);
                System.out.println(new Gson().toJson(loan));

                this.db.addLoan(loan);
                //showUserMessage("Added new loan successfully!");

                progress = new ProgressDialog(this);
                progress.setTitle(getString(R.string.saving));
                progress.setMessage(getString(R.string.saving_msg));
                progress.setProgressStyle(ProgressDialog.STYLE_SPINNER);
                progress.setIndeterminate(true);
                progress.show();

                new Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        checkAndroidVersion(loan.getLoanAmount(),loan.getLoanGivenDate(),loan.getTelephoneNumber());
                        progress.dismiss();
                        db.close();
                        finish();
                    }
                }, TIME_OUT);


            }catch (ParseException e){
                showUserMessage("Add new loan failed!. Check your inputs");
            }
        }

    }

    @Override
    public void onBackPressed() {
        db.close();
        finish();
    }

    private void showUserMessage(String message){
        Snackbar.make(relativeLayout,message, Snackbar.LENGTH_LONG).show();
    }


    /* After user decided on a date, store those in our calendar variable and then start the TimePickerDialog immediately */
    private final DatePickerDialog.OnDateSetListener mDateDataSet = new DatePickerDialog.OnDateSetListener() {
        @Override
        public void onDateSet(DatePicker view, int year, int monthOfYear, int dayOfMonth) {
            mCalendar.set(Calendar.YEAR, year);
            mCalendar.set(Calendar.MONTH, monthOfYear);
            mCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            et_date.setText(format.format(mCalendar.getTime()));
        }
    };

    /* Define the onClickListener, and start the DatePickerDialog with users current time */
    private final View.OnClickListener textListener = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            mCalendar = Calendar.getInstance();
            new DatePickerDialog(mActivity, mDateDataSet, mCalendar.get(Calendar.YEAR),
                    mCalendar.get(Calendar.MONTH), mCalendar.get(Calendar.DAY_OF_MONTH)).show();
        }
    };


    private void sendMessage(double loanAmount, Date loanGivenDate,String tel){

        //Get the SmsManager instance and call the sendTextMessage method to send message
        String msg = "D & A Capital (pvt) Limited" + "\n"
                + "Loan Given Date : " + format.format(loanGivenDate) + "\n"
                + "Loan Amount : LKR " + String.format("%.2f",loanAmount) + "\n"
                + "Please pay the installments on time." + "\n"
                + "Thank You!";


        SmsManager sms = SmsManager.getDefault();
        sms.sendTextMessage(tel.trim(), "D & A Capital",msg, null,null);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == 123) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                System.out.println("Permission has been granted!");
            } else {
                System.out.println("Permission has been denied or request cancelled");
            }
        }
    }

    public void checkAndroidVersion(double loanAmount, Date loanGivenDate,String tel){

        if (Build.VERSION.SDK_INT >= 23) {
            int checkCallPhonePermission = ContextCompat.checkSelfPermission(AddNewLoanActivity.this,Manifest.permission.SEND_SMS);
            if(checkCallPhonePermission != PackageManager.PERMISSION_GRANTED){
                ActivityCompat.requestPermissions(AddNewLoanActivity.this,new String[]{Manifest.permission.SEND_SMS},123);
                return;
            }else{
                sendMessage(loanAmount,loanGivenDate,tel);
            }
        } else {
            sendMessage(loanAmount,loanGivenDate,tel);
        }
    }

}

