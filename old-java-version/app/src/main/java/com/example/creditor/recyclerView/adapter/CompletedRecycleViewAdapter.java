package com.example.creditor.recyclerView.adapter;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.recyclerView.view_holder.CompletedViewHolder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

public class CompletedRecycleViewAdapter extends RecyclerView.Adapter<CompletedViewHolder> implements Filterable {

    private List<Loan> loanList;
    private List<Loan> loanListFull;
    private CardView cardView;
    private Context context;
    private SimpleDateFormat format;
    private LoanListener loanListener;


    public CompletedRecycleViewAdapter(List<Loan> loanList, Context context) {
        this.format = new SimpleDateFormat("EEEE, MMM dd");
        this.context = context;
        this.loanList = loanList;
        this.loanListFull = new ArrayList<>(loanList);
    }

    @NonNull
    @Override
    public CompletedViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        View view = LayoutInflater.from(viewGroup.getContext()).inflate(R.layout.completed_loan_card_view, viewGroup, false);
        cardView = (CardView) view;
        return new CompletedViewHolder(view, context);
    }

    @Override
    public void onBindViewHolder(@NonNull final CompletedViewHolder completedViewHolder, final int i) {
        final Loan loan = loanList.get(i);
        if(loan.getName() != null){
            completedViewHolder.name.setText(loan.getName());
        }
        if(loan.getTelephoneNumber() != null){
            completedViewHolder.tel.setText(loan.getTelephoneNumber());
        }
        if(loan.getAddress() != null){
            completedViewHolder.address.setText(loan.getAddress());
        }

        completedViewHolder.loanGivenDate.setText(format.format(loan.getLoanGivenDate()));
        completedViewHolder.amount.setText("LKR " + String.format("%.2f",loan.getLoanAmount()));
        completedViewHolder.interestRate.setText(String.format("%.2f",loan.getInterestRate())+"%");
        completedViewHolder.period.setText(loan.getInstallmentPeriod().name());


        completedViewHolder.delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                alertMessage(i);
            }
        });

        completedViewHolder.call.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:"+loan.getTelephoneNumber().trim()));
                context.startActivity(intent);
            }
        });

    }


    private void alertMessage(final int i) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Warning Message");
        builder.setMessage("Are you sure you want to permanently delete?")
                .setPositiveButton("CANCEL", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("YES", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {
                        loanListener.removeLoan(i);
                        dialog.dismiss();

                    }
                });
        builder.create().show();
    }


    public void onAttachedToRecyclerView(@NonNull RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);

       try {
           loanListener = (LoanListener) context;
        } catch (ClassCastException e) {
            throw new ClassCastException(context.toString() + " must implement LoaListener ");
        }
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
                        String date = format.format(loan.getLoanGivenDate()).trim().toLowerCase();
                        if(date.contains(pattern)){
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
    public int getItemCount()
    {
        return loanList == null ? 0 : loanList.size();
    }

    public interface LoanListener { void removeLoan(int i);}

    @Override
    public Filter getFilter() {
        return this.loanFilter;
    }
}


