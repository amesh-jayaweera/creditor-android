package com.example.creditor.util;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsManager;

import com.example.creditor.dto.Loan;
import com.example.creditor.ui.AppConstants;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

public class TaskHandler {

    private SimpleDateFormat format,userFormat;
    private DatabaseHandler db;
    private Date today;
    private List<Loan> loanList;
    private Context context;
    private static final int MY_PERMISSIONS_REQUEST_SEND_SMS =0 ;

    public TaskHandler(Context context){
        this.context = context;
        this.format = new SimpleDateFormat("yyyy-MM-dd");
        this.userFormat = new SimpleDateFormat("EEEE, MMM dd");
        this.db = new DatabaseHandler(context);
        this.today = Calendar.getInstance().getTime();
         this.loanList = this.db.getLoansByStatus(LoanStatus.ON_GOING);
    }

    public void updateOnGoingLoans(){
        for(Loan loan : loanList){
            if((loan.getNoOfInstallmentsDid() + loan.getNoOfMissingInstallments() + 1) != loan.getNoOfInstallments()){
                if(today.after(DateUtil.addDays(loan.getNextInstallmentDate(),3))){
                    loan.setNoOfMissingInstallments(loan.getNoOfMissingInstallments() + 1);
                    loan.setNextInstallment(loan.getNextInstallment() + loan.getInstallment());
                    if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY.name())){
                        loan.setNextInstallmentDate(DateUtil.addDays(loan.getNextInstallmentDate(),7));
                    }else{
                        loan.setNextInstallmentDate(DateUtil.addDays(loan.getNextInstallmentDate(),30));
                    }
                    int res = this.db.paid(loan, (byte) 31);
                }
            }else {
                if(today.after(DateUtil.addDays(loan.getNextInstallmentDate(),3))){
                    loan.setStatus(LoanStatus.PERIOD_OVER);
                    int res = this.db.paid(loan, (byte) 21);
                }
            }
        }
    }

    public void sendNotificationMessages(){
        for(Loan loan : loanList){
            if(today.before(loan.getNextInstallmentDate())){
                long days = (loan.getNextInstallmentDate().getTime() - today.getTime()) / (AppConstants.DAY_CONVERSION);
                if((days > 0) && ( days == 2)){
                    sendMessage(loan);
                }
            }
        }
    }

    private void sendMessage(Loan loan){

//        //Getting intent and PendingIntent instance
//        Intent intent = new Intent(context.getApplicationContext(),context.getClass());
//        PendingIntent pi = PendingIntent.getActivity(context.getApplicationContext(), 0, intent,0);

        //Get the SmsManager instance and call the sendTextMessage method to send message
        String msg = "D & A Capital" + "\n" + "Next Installment Date : " + userFormat.format(loan.getNextInstallmentDate()) + "\n"
                + "Instalment Amount : LKR " + String.format("%.2f",loan.getNextInstallment())
                + "\n" + "Please pay the installment on time." + "\n" + "Thank You!";
        SmsManager sms = SmsManager.getDefault();
        sms.sendTextMessage(loan.getTelephoneNumber().trim(), null,msg, null,null);
    }

    public void DBClose(){
        this.db.close();
    }



}
