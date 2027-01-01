package com.example.creditor.recyclerView.view_holder;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.creditor.R;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class CompletedViewHolder extends RecyclerView.ViewHolder {

public TextView name,tel,amount,interestRate,loanGivenDate,address,period;
public Button delete;
public ImageView call;

        public CompletedViewHolder(@NonNull final View itemView, final Context context) {
                super(itemView);

                this.name = itemView.findViewById(R.id.txt_card_view_name_completed);
                this.tel = itemView.findViewById(R.id.txt_card_view_tel_completed);
                this.amount = itemView.findViewById(R.id.txt_card_view_amount_completed);
                this.interestRate = itemView.findViewById(R.id.txt_card_view_interest_rate_completed);
                this.loanGivenDate = itemView.findViewById(R.id.txt_card_view_loan_given_date_completed);
                this.address = itemView.findViewById(R.id.txt_card_view_address_completed);
                this.period = itemView.findViewById(R.id.txt_card_view_interest_period_completed);
                this.delete = itemView.findViewById(R.id.btn_card_view_delete_completed);
                this.call = itemView.findViewById(R.id.img_get_call_completed);
        }

}
