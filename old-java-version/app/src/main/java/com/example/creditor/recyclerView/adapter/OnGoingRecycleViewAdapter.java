package com.example.creditor.recyclerView.adapter;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.recyclerView.view_holder.OnGoingViewHolder;
import com.example.creditor.ui.AppConstants;
import com.example.creditor.ui.LoanDetailsActivity;
import com.example.creditor.ui.PaidDialog;
import com.example.creditor.util.DateUtil;
import com.example.creditor.util.LoanStatus;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.RecyclerView;

public class OnGoingRecycleViewAdapter extends RecyclerView.Adapter<OnGoingViewHolder> implements Filterable {

    private final List<Loan> loanList;
    private List<Loan> loanListFull;
    private CardView cardView;
    private Context context;
    private SimpleDateFormat format;
    private Date today;
    private Date yesterday;
    private Date tomorrow;
    private String todayStr, yesterdayStr, tomorrowStr;
    private FragmentManager manager;


    public OnGoingRecycleViewAdapter(List<Loan> loanList, Context context) {
        this.format = new SimpleDateFormat("EEEE, MMM dd");
        this.today = Calendar.getInstance().getTime();
        this.yesterday = DateUtil.addDays(today, -1);
        this.tomorrow = DateUtil.addDays(today, 1);
        this.todayStr = format.format(today).trim();
        this.yesterdayStr = format.format(yesterday).trim();
        this.tomorrowStr = format.format(tomorrow).trim();
        this.context = context;
        this.loanList = loanList;
        this.loanListFull = new ArrayList<>(this.loanList);
    }

    @NonNull
    @Override
    public OnGoingViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View view = LayoutInflater.from(viewGroup.getContext()).inflate(R.layout.loan_cardview, viewGroup, false);
        cardView = (CardView) view;
        return new OnGoingViewHolder(view, context);
    }

    @Override
    public void onBindViewHolder(@NonNull final OnGoingViewHolder onGoingViewHolder, final int i) {
        final Loan loan = loanList.get(i);
        if (loan.getName() != null) {
            onGoingViewHolder.name.setText(loan.getName());
        }
        if (loan.getTelephoneNumber() != null) {
            onGoingViewHolder.tel.setText(loan.getTelephoneNumber());
        }

        onGoingViewHolder.amount.setText("LKR " + String.format("%.2f",loan.getLoanAmount()));
        onGoingViewHolder.dueAmount.setText("LKR " + String.format("%.2f",((loan.getLoanAmount()*(100.0 + loan.getInterestRate())/100.0)-(loan.getPaidAmount()))));

        if(!loan.getStatus().name().equals(LoanStatus.PERIOD_OVER.name())){
            onGoingViewHolder.nextInstallment.setText("LKR " + String.format("%.2f",loan.getNextInstallment()));

            String date = format.format(loan.getNextInstallmentDate()).trim();

            if (date.equals(todayStr)) {
                onGoingViewHolder.nextInstallmentDate.setText("Today");
                onGoingViewHolder.nextInstallmentDate.setTextColor(ContextCompat.getColor(this.context,R.color.colorPurple));
            } else if (date.equals(tomorrowStr)) {
                onGoingViewHolder.nextInstallmentDate.setText("Tomorrow");
                onGoingViewHolder.nextInstallmentDate.setTextColor(ContextCompat.getColor(this.context,R.color.dark_green));
            } else if (date.equals(yesterdayStr)) {
                onGoingViewHolder.nextInstallmentDate.setText("Yesterday");
                onGoingViewHolder.nextInstallmentDate.setTextColor(ContextCompat.getColor(this.context,R.color.red));
            } else {
                onGoingViewHolder.nextInstallmentDate.setText(date);
                if(today.after(loan.getNextInstallmentDate())){
                    onGoingViewHolder.nextInstallmentDate.setTextColor(ContextCompat.getColor(this.context,R.color.red));
                    long days = (today.getTime() - loan.getNextInstallmentDate().getTime()) / (AppConstants.DAY_CONVERSION);
                    onGoingViewHolder.message.setText("Delayed by " + days + " days");
                }else{
                    onGoingViewHolder.nextInstallmentDate.setTextColor(ContextCompat.getColor(this.context,R.color.dark_green));
                }
            }



        }else{
            onGoingViewHolder.nextInstallment.setText("-");
            onGoingViewHolder.linearLayoutNextInstallmentDate.setVisibility(View.GONE);
            onGoingViewHolder.message.setText("Installment period is over!");
        }


        onGoingViewHolder.call.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:"+loan.getTelephoneNumber().trim()));
                context.startActivity(intent);
            }
        });

        onGoingViewHolder.paid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDialog(loan.getId(),i);
            }
        });

        onGoingViewHolder.view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(context, LoanDetailsActivity.class);
                intent.putExtra("ID",loan.getId());
                context.startActivity(intent);
            }
        });

    }

    void openDialog(int i,int index){
        PaidDialog dialog = new PaidDialog();
        Bundle args = new Bundle();
        args.putInt("ID",i);
        args.putInt("INDEX",index);
        dialog.setArguments(args);
        FragmentManager manager = ((AppCompatActivity)context).getSupportFragmentManager();
        dialog.show(manager,"");
    }


    @Override
    public int getItemCount() {
        return loanList == null ? 0 : loanList.size();
    }

    private Filter loanFilter = new Filter() {
        @Override
        protected FilterResults performFiltering(CharSequence constraint) {

            List<Loan> filteredLoanList = new ArrayList<>();

            if (constraint == null || constraint.length() == 0) {
                filteredLoanList.addAll(loanListFull);
            } else {
                String pattern = constraint.toString().toLowerCase().trim();

                for (Loan loan : loanListFull) {

                    if (loan.getName() != null && loan.getName().toLowerCase().contains(pattern)) {
                        filteredLoanList.add(loan);
                    }else if (loan.getTelephoneNumber() != null && loan.getTelephoneNumber().toLowerCase().contains(pattern)) {
                        filteredLoanList.add(loan);
                    }else if (loan.getLoanGivenDate() != null ) {
                        String date = format.format(loan.getNextInstallmentDate()).trim().toLowerCase();
                        if("today".contains(pattern)){
                            if(date.equals(todayStr.toLowerCase())){
                                filteredLoanList.add(loan);
                            }
                        }if("yesterday".contains(pattern)) {
                            if (date.equals(yesterdayStr.toLowerCase())) {
                                filteredLoanList.add(loan);
                            }
                        }if("tomorrow".contains(pattern)){
                            if(date.equals(tomorrowStr.toLowerCase())){
                                filteredLoanList.add(loan);
                            }
                        }if(date.contains(pattern)){
                            filteredLoanList.add(loan);
                        }
                    }
            }
        }

        FilterResults results = new FilterResults();
        results.values = filteredLoanList;

        return results;
    }
        @Override
        protected void publishResults(CharSequence constraint, FilterResults results) {
            loanList.clear();
            loanList.addAll((List) results.values);
            notifyDataSetChanged();
        }
    };




    @Override
    public Filter getFilter() {
        return this.loanFilter;
    }

}

