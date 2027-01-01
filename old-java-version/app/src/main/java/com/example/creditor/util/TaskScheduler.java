package com.example.creditor.util;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;

public class TaskScheduler extends BroadcastReceiver {


    @Override
    public void onReceive(Context context, Intent intent) {
        TaskHandler taskHandler = new TaskHandler(context);
        taskHandler.updateOnGoingLoans();
        taskHandler.sendNotificationMessages();
        taskHandler.DBClose();
    }


}
