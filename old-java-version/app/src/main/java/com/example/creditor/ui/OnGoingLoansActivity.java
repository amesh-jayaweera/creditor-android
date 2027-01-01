package com.example.creditor.ui;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.view.View;
import android.widget.RelativeLayout;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.recyclerView.adapter.OnGoingRecycleViewAdapter;
import com.example.creditor.util.DatabaseHandler;
import com.example.creditor.util.LoanStatus;
import com.google.android.material.snackbar.Snackbar;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class OnGoingLoansActivity extends AppCompatActivity  implements PaidDialog.PaidListener {

    private static final String TAG = "OnGoingLoansActivity";
    private Toolbar toolbar;
    private RecyclerView recyclerView;
    private List<Loan> loanList;
    private DatabaseHandler db;
    private SearchView searchView;
    private OnGoingRecycleViewAdapter adapter;
    public static Activity activity;
    private SimpleDateFormat format = new SimpleDateFormat("E, dd MMM yyyy HH:mm");
    private RelativeLayout relativeLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_on_going_loans);
        activity = this;
        toolbar = (Toolbar) findViewById(R.id.my_toolbar_on_going);
        toolbar.setTitle("On Going");
        this.toolbar.setTitleTextAppearance(this,R.style.ActionBarTitle);
        // Setting toolbar as the ActionBar with setSupportActionBar() call
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        recyclerView = findViewById(R.id.recycler_view_on_going_loans);
        searchView = (SearchView) findViewById(R.id.search_view);
        searchView.setMaxWidth(Integer.MAX_VALUE);
        relativeLayout = findViewById(R.id.relative_layout_on_going);

        this.toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                db.close();
                searchView.setIconified(true);
                finish();
            }
        });

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.SEND_SMS}, 123);
        } else {
            System.out.println("Permission Granted!");
        }

        this.db = new DatabaseHandler(this);
        loanList = this.db.getLoansByStatus(LoanStatus.PERIOD_OVER);
        loanList.addAll(this.db.getLoansByStatus(LoanStatus.ON_GOING));

        Collections.sort(loanList, new Comparator<Loan>() {
            @Override
            public int compare(Loan o1, Loan o2) {
                return o1.getNextInstallmentDate().compareTo(o2.getNextInstallmentDate());
            }
        });

        loadRecyclerView();

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                return false;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                adapter.getFilter().filter(newText);
                return false;
            }
        });

    }


    @Override
    public void onBackPressed() {
        db.close();
        finish();
    }

    void loadRecyclerView() {
       recyclerView.setLayoutManager(new LinearLayoutManager(this));
       adapter = new OnGoingRecycleViewAdapter(loanList,this);
       recyclerView.setAdapter(adapter);
   }

    @Override
    public void sendData(int id, String paidAmount, String nextInstallmentDate,String nextInstallment,byte status,int remainNoOfMissingInstallments,int index) {
        Loan loan = db.getLoanByID(id);

        Date installmentDate = loan.getNextInstallmentDate();
        double paid = Double.parseDouble(paidAmount);

        switch (status){
            case 11:
                try {
                    loan.setPaidAmount(loan.getPaidAmount() + Double.parseDouble(paidAmount));
                    loan.setNextInstallmentDate(format.parse(nextInstallmentDate));
                    loan.setNextInstallment(Double.parseDouble(nextInstallment));
                    loan.setNoOfInstallmentsDid(loan.getNoOfInstallmentsDid() + loan.getNoOfMissingInstallments() + 1);
                    loan.setNoOfMissingInstallments(0);
                } catch (ParseException e) {
                    System.out.println(e.getMessage());
                }
                break;
            case 12: case 21:
                loan.setStatus(LoanStatus.COMPLETED);
                break;
            case 13:
                try {
                    loan.setPaidAmount(loan.getPaidAmount() + Double.parseDouble(paidAmount));
                    loan.setNextInstallmentDate(format.parse(nextInstallmentDate));
                    loan.setNextInstallment(Double.parseDouble(nextInstallment));
                    loan.setNoOfInstallmentsDid(loan.getNoOfInstallmentsDid() + remainNoOfMissingInstallments + 1);
                    loan.setNoOfMissingInstallments(loan.getNoOfMissingInstallments() - remainNoOfMissingInstallments);
                } catch (ParseException e) {
                    System.out.println(e.getMessage());
                }
                break;
            case 14: case 15:
                try {
                    loan.setPaidAmount(loan.getPaidAmount() + Double.parseDouble(paidAmount));
                    loan.setNextInstallmentDate(format.parse(nextInstallmentDate));
                    loan.setNextInstallment(Double.parseDouble(nextInstallment));
                    loan.setNoOfInstallmentsDid(loan.getNoOfInstallmentsDid() + loan.getNoOfMissingInstallments() + -1 * (remainNoOfMissingInstallments + 1) + 1);
                    loan.setNoOfMissingInstallments(0);
                } catch (ParseException e) {
                    System.out.println(e.getMessage());
                }
                break;
            case 22:
                loan.setPaidAmount(loan.getPaidAmount() + Double.parseDouble(paidAmount));
                loan.setStatus(LoanStatus.PERIOD_OVER);
                break;
        }

        if(db.paid(loan,status) != 0){
            loanList.set(index,loan);
            adapter.notifyItemChanged(index);
            Snackbar.make(relativeLayout,"Payment success!",Snackbar.LENGTH_LONG).show();
          checkAndroidVersion(paid,loan);
        }else{
            Snackbar.make(relativeLayout,"Payment failed!,Try again",Snackbar.LENGTH_LONG).show();
        }
    }


    private void sendMessage(double paid,Loan loan){

        //Getting intent and PendingIntent instance
//        Intent intent = new Intent(this.getApplicationContext(),this.getClass());
//        PendingIntent pi = PendingIntent.getActivity(this.getApplicationContext(), 0, intent,0);

        double due = (loan.getLoanAmount() * (100.0 + loan.getInterestRate())/100.0)-(loan.getPaidAmount());
        //Get the SmsManager instance and call the sendTextMessage method to send message

        System.out.println(" >>>>>>>>>>>>>>>>>>>>>>> "  + loan.getStatus().name());
        String msg;
        if(!loan.getStatus().name().equals(LoanStatus.COMPLETED.name())){
            msg = "D & A Capital" + "\n"
                    + "Installment Date : " + format.format(Calendar.getInstance().getTime()) + "\n"
                    + "Installment Amount : LKR " + String.format("%.2f",paid) + "\n"
                    + "Due Amount : LKR " + String.format("%.2f",due) + "\n"
                    + "Thank You!";
        }else{
            msg = "D & A Capital" + "\n"
                    + "Installment Date : " + format.format(Calendar.getInstance().getTime()) + "\n"
                    + "Installment Amount : LKR " + String.format("%.2f",paid) + "\n"
                    + "Your loan has been completed." + "\n"
                    + "Thank You!";
        }



        System.out.println(msg);

        SmsManager sms = SmsManager.getDefault();
        System.out.println("Tel : " + loan.getTelephoneNumber().trim());
        sms.sendTextMessage(loan.getTelephoneNumber().trim(), "D & A Capital",msg, null,null);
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

    public void checkAndroidVersion(double paid,Loan loan){

        if (Build.VERSION.SDK_INT >= 23) {
            int checkCallPhonePermission = ContextCompat.checkSelfPermission(OnGoingLoansActivity.this,Manifest.permission.SEND_SMS);
            if(checkCallPhonePermission != PackageManager.PERMISSION_GRANTED){
                ActivityCompat.requestPermissions(OnGoingLoansActivity.this,new String[]{Manifest.permission.SEND_SMS},123);
                return;
            }else{
                sendMessage(paid,loan);
            }
        } else {
            sendMessage(paid,loan);
        }
    }
}
