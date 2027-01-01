package com.example.creditor.recyclerView.view_holder;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.creditor.R;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class OnGoingViewHolder extends RecyclerView.ViewHolder {

    public TextView name,tel,amount,dueAmount,nextInstallment,nextInstallmentDate,message;
    public Button paid,view;
    public ImageView call;
    public LinearLayout linearLayoutNextInstallmentDate;

    public OnGoingViewHolder(@NonNull final View itemView, final Context context) {
        super(itemView);

        this.name = itemView.findViewById(R.id.txt_card_view_name);
        this.tel = itemView.findViewById(R.id.txt_card_view_tel);
        this.amount = itemView.findViewById(R.id.txt_card_view_amount);
        this.dueAmount = itemView.findViewById(R.id.txt_card_view_due_amount);
        this.nextInstallment = itemView.findViewById(R.id.txt_card_view_next_installment);
        this.nextInstallmentDate = itemView.findViewById(R.id.txt_card_view_next_installment_date);
        this.paid = itemView.findViewById(R.id.btn_card_view_paid);
        this.view = itemView.findViewById(R.id.btn_card_view_view);
        this.call = itemView.findViewById(R.id.img_get_call_on_going);
        this.message = itemView.findViewById(R.id.txt_warning_message);
        this.linearLayoutNextInstallmentDate = itemView.findViewById(R.id.linear_layout_next_installment_date);
    }

}
