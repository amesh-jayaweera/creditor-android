package com.example.creditor.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.util.DatabaseHandler;
import com.example.creditor.util.DateUtil;
import com.example.creditor.util.InstallmentPeriod;
import com.example.creditor.util.LoanStatus;
import com.example.creditor.util.Validator;

import java.text.SimpleDateFormat;

import androidx.appcompat.app.AppCompatDialogFragment;
import androidx.core.content.ContextCompat;

public class PaidDialog extends AppCompatDialogFragment {

    private Boolean validate = false;
    private PaidListener listener;
    private TextView et_paidAmount,et_nextInstallmentDate,et_nextInstallment,et_nextInstallmentTxt;
    private int ID,noOfInstallments,noOfInstallmentsDid,noOfMissingInstallments,remainNoOfMissingInstallments,INDEX;
    private Loan loan;
    private DatabaseHandler db;
    private SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
    private double nextInstallment,totalAmount,paidAmount,dueAmount,temp;
    private boolean flag;
    private byte status;



    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {

        validate = false;

        final AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());

        LayoutInflater inflater = getActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.activity_paid_dialog, null);
        this.db = new DatabaseHandler(this.getContext());
        this.ID = getArguments().getInt("ID");
        this.INDEX = getArguments().getInt("INDEX");
        this.et_paidAmount = view.findViewById(R.id.txt_paid_amount_dialog);
        this.et_nextInstallmentDate = view.findViewById(R.id.txt_next_installment_date_dialog);
        this.et_nextInstallment = view.findViewById(R.id.txt_next_installment_dialog);
        this.et_nextInstallmentTxt = view.findViewById(R.id.txt_next_installment_date_dialog_txt);

        this.loan = this.db.getLoanByID(ID);

        this.noOfInstallments = loan.getNoOfInstallments();
        this.noOfInstallmentsDid = loan.getNoOfInstallmentsDid();
        this.noOfMissingInstallments = loan.getNoOfMissingInstallments();
        this.totalAmount = loan.getLoanAmount() * ((100.0 + loan.getInterestRate()) / 100.0);
        this.paidAmount = loan.getPaidAmount();
        this.dueAmount = this.totalAmount - this.paidAmount;
        this.nextInstallment = loan.getNextInstallment();

        this.et_nextInstallmentDate.setTextColor(Color.BLACK);
        this.et_paidAmount.setText(String.format("%.2f",this.loan.getNextInstallment()));

        if(!loan.getStatus().name().equals(LoanStatus.PERIOD_OVER.name())){
            if((this.noOfInstallmentsDid + this.noOfMissingInstallments) == (this.noOfInstallments - 1)){
                flag = true;
                this.et_nextInstallmentDate.setText("Installment Period is Over");
                this.et_nextInstallmentDate.setTextColor(Color.RED);
                this.et_nextInstallment.setText(String.format("%.2f",dueAmount));
                et_nextInstallmentTxt.setText(R.string.due_amount);
                if(dueAmount == 0.0){
                    status = 21;
                }else{
                    status = 22;
                }
                remainNoOfMissingInstallments = 0;
            }else{
                flag = false;
                et_nextInstallmentTxt.setText(R.string.next_installment_LKR);
                if(this.loan.getInstallmentPeriod().name().equals(InstallmentPeriod.DAILY.name())){
                    this.et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),1)));
                }
                else if(this.loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY.name())){
                    this.et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),7)));
                }else {
                    this.et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),30)));
                }
                this.et_nextInstallment.setText(String.format("%.2f",loan.getInstallment()));
                status = 11;
                remainNoOfMissingInstallments = 0;
            }
        }else {
            flag = true;
            this.et_nextInstallmentDate.setText("Installment Period is Over");
            this.et_nextInstallmentDate.setTextColor(Color.RED);
            this.et_nextInstallment.setText(String.format("%.2f",dueAmount));
            et_nextInstallmentTxt.setText(R.string.due_amount);
            if(dueAmount == 0.0){
                status = 21;
            }else{
                status = 22;
            }
            remainNoOfMissingInstallments = 0;
        }



        builder.setView(view)
                .setCancelable(false)
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        db.close();
                    }
                })
                .setPositiveButton("Paid", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {

                    }
                });

        this.et_paidAmount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if(et_paidAmount.getText().toString().isEmpty()){
                    et_paidAmount.setError("Paid Amount is required!");
                }else {
                    if (!Validator.isFloat(et_paidAmount.getText().toString())) {
                        et_paidAmount.setError("Invalid Input!");
                    } else {
                        if (Double.parseDouble(et_paidAmount.getText().toString()) <= 0.0) {
                            et_paidAmount.setError("The paid amount is zero!");
                        }else{
                            // set next installment amount
                            if(!flag){
                                temp = dueAmount - Double.parseDouble(et_paidAmount.getText().toString());
                                if(temp < 0.0 || temp < 0){
                                    validate = false;
                                    et_paidAmount.setError("Invalid Amount!");
                                    et_nextInstallment.setText("0.0");
                                    et_nextInstallmentDate.setText("None");
                                    et_nextInstallmentDate.setTextColor(Color.BLACK);
                                }else if(temp == 0 || temp == 0.0){
                                    validate = true;
                                    status = 12;
                                    remainNoOfMissingInstallments = 0;
                                    et_nextInstallmentDate.setText("Completed loan before the time!");
                                    et_nextInstallmentDate.setTextColor(ContextCompat.getColor(getContext(),R.color.dark_green));
                                    et_nextInstallment.setText("0.0");
                                }else{
                                    validate = true;
                                    if(Double.parseDouble(et_paidAmount.getText().toString()) == nextInstallment){
                                        status = 11;
                                        remainNoOfMissingInstallments = 0;
                                        et_nextInstallmentDate.setTextColor(Color.BLACK);
                                        if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.DAILY.name())){
                                            et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),1)));
                                        }
                                        else if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY.name())){
                                            et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),7)));
                                        }else {
                                            et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),30)));
                                        }
                                        et_nextInstallment.setText(String.format("%.2f",loan.getInstallment()));
                                    } else if(Double.parseDouble(et_paidAmount.getText().toString())  < nextInstallment){

                                        if(Double.parseDouble(et_paidAmount.getText().toString()) <= loan.getInstallment()){
                                            remainNoOfMissingInstallments = 0;
                                        }else {
                                            double t = Double.parseDouble(et_paidAmount.getText().toString()) - loan.getInstallment();
                                            double x =  t/loan.getInstallment();
                                            int tempNoOfInstallments = (int) Math.floor(x);
                                            remainNoOfMissingInstallments = tempNoOfInstallments;
                                        }

                                        status = 13;
                                        et_nextInstallmentDate.setTextColor(Color.BLACK);
                                        if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.DAILY.name())){
                                            et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),1)));
                                        }
                                        else if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY.name())){
                                            et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),7)));
                                        }else {
                                            et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),30)));
                                        }
                                        et_nextInstallment.setText(String.format("%.2f",(loan.getInstallment() + (nextInstallment - Double.parseDouble(et_paidAmount.getText().toString())))));
                                    } else {

                                        double t = (Double.parseDouble(et_paidAmount.getText().toString()) - nextInstallment);
                                        double x =  t/loan.getInstallment();
                                        int tempNoOfInstallments = (int) Math.floor(x);

                                        et_nextInstallmentDate.setTextColor(Color.BLACK);
                                        if(tempNoOfInstallments >= 1){
                                            status = 14;
                                            remainNoOfMissingInstallments = -(tempNoOfInstallments) - 1;
                                            et_nextInstallment.setText(String.format("%.2f",(loan.getInstallment() - (t - tempNoOfInstallments * loan.getInstallment()))));
                                            if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.DAILY.name())){
                                                et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),(1 * (tempNoOfInstallments + 1)))));
                                            }
                                            else if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY.name())){
                                                et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),(7 * (tempNoOfInstallments + 1)))));
                                            }else {
                                                et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),(30 * (tempNoOfInstallments + 1)))));
                                            }
                                        }else{
                                            status = 15;
                                            remainNoOfMissingInstallments = -1;
                                            et_nextInstallment.setText(String.format("%.2f",(loan.getInstallment() - t)));
                                            if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.DAILY.name())){
                                                et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),1)));
                                            }
                                            else if(loan.getInstallmentPeriod().name().equals(InstallmentPeriod.WEEKLY.name())){
                                                et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),7)));
                                            }else {
                                                et_nextInstallmentDate.setText(format.format(DateUtil.addDays(loan.getNextInstallmentDate(),30)));
                                            }
                                        }
                                    }
                                }
                            }else{
                                et_nextInstallmentDate.setText("Installment Period is Over");
                                et_nextInstallmentDate.setTextColor(Color.RED);
                                temp = dueAmount - Double.parseDouble(et_paidAmount.getText().toString());
                                if(temp < 0.0 || temp < 0){
                                    validate = false;
                                    et_nextInstallment.setError("Invalid Amount!");
                                    et_nextInstallment.setText("0.0");
                                }else if(temp == 0 || temp == 0.0){
                                    remainNoOfMissingInstallments = 0;
                                    validate = true;
                                    status = 21;
                                    et_nextInstallment.setText("0.0");
                                }else{
                                    validate = true;
                                    status = 22;
                                    remainNoOfMissingInstallments = 0;
                                    et_nextInstallment.setText(String.format("%.2f",temp));
                                }
                            }
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }
        });


        final AlertDialog alertDialog = builder.create();
        alertDialog.getWindow().setLayout(600,500);
        alertDialog.show();

        Button theButton = alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
        theButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                validate = true;
                if(et_paidAmount.getText().toString().isEmpty()){
                    validate = false;
                    et_paidAmount.setError("Paid Amount is required!");
                }else {
                    if(!Validator.isFloat(et_paidAmount.getText().toString())){
                        validate = false;
                        et_paidAmount.setError("Invalid Input!");
                    }else{
                        if(Double.parseDouble(et_paidAmount.getText().toString()) == 0.0){
                            validate = false;
                            et_paidAmount.setError("The paid amount is zero!");
                        }
                    }
                }

                if(validate){
                    alertDialog.dismiss();
                    alertMessage(ID,et_paidAmount.getText().toString(),et_nextInstallmentDate.getText().toString(),et_nextInstallment.getText().toString(),remainNoOfMissingInstallments);
                }

            }
        });

        return alertDialog;
    }

    private void alertMessage(final int ID, final String paidAmount, final String nextInstallmentDate, final String nextInstallment, final int remainNoOfMissingInstallments) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Confirm");
        builder.setMessage("Are you sure you?")
                .setPositiveButton("CANCEL", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {
                        db.close();
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("YES", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {
                        db.close();
                        dialog.dismiss();
                        listener.sendData(ID, paidAmount, nextInstallmentDate, nextInstallment,status,remainNoOfMissingInstallments,INDEX);
                    }
                });
        builder.create().show();
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);

        try {
            listener = (PaidListener) context;
        }catch (ClassCastException e){
            throw new ClassCastException(context.toString() + " must implement PaidListener ");
        }

    }

    public interface PaidListener{
        void sendData(int id,String paidAmount,String nextInstallmentDate,String nextInstallment,byte status,int remainNoOfMissingInstallments,int index);
    }

    @Override
    public void onResume() {
        super.onResume();

        DisplayMetrics metrics = getResources().getDisplayMetrics();

        int deviceWidth = metrics.widthPixels;

        int deviceHeight = metrics.heightPixels;


        float widthInPercentage =  ( (float) 900 / 1080 )  * 100;

        float heightInPercentage =  ( (float) 1100 / 1794 ) * 100;

        int mLayoutWidth = (int) ( (widthInPercentage * deviceWidth) / 100 );

        int mLayoutHeight = (int) ( (heightInPercentage * deviceHeight) / 100 );

        ViewGroup.LayoutParams params = getDialog().getWindow().getAttributes();
        params.width = mLayoutWidth;
        params.height = mLayoutHeight;
        getDialog().getWindow().setAttributes((android.view.WindowManager.LayoutParams) params);
    }

}

