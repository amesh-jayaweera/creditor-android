package com.example.creditor.util;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.creditor.dto.Loan;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

public class DatabaseHandler extends SQLiteOpenHelper {

    private static final int DATABASE_VERSION = 4;
    private static final String DATABASE_NAME = "creditorDB";
    private static final String TABLE_LOANS = "loans";
    private static final SimpleDateFormat SIMPLE_DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd");

    // COLUMN FIELDS
    private static final String KEY_ID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_TELEPHONE_NUMBER = "telephoneNumber";
    private static final String KEY_ADDRESS = "address";
    private static final String KEY_LOAN_AMOUNT = "loanAmount";
    private static final String KEY_INTEREST_RATE = "interestRate";
    private static final String KEY_NO_OF_INSTALLMENTS = "noOfInstallments";
    private static final String KEY_LOAN_GIVEN_DATE = "loanGivenDate";
    private static final String KEY_INTEREST_PERIOD = "interestPeriod";
    private static final String KEY_ALLOW_SEND_NOTIFICATION_MESSAGES = "allowSendNotificationMessages";
    private static final String KEY_LOAN_STATUS = "status";
    private static final String KEY_PAID_AMOUNT = "paidAmount";
    private static final String KEY_INSTALLMENT = "installment";
    private static final String KEY_NO_OF_MISSING_INSTALLMENTS = "noOfMissingInstallments";
    private static final String KEY_NEXT_INSTALLMENT_DATE = "nextInstallmentDate";
    private static final String KEY_NEXT_INSTALLMENT = "nextInstallment";
    private static final String KEY_NO_OF_INSTALLMENTS_DID = "noOfInstallmentsDid";



    public DatabaseHandler(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        //3rd argument to be passed is CursorFactory instance
    }

    // Creating Tables
    @Override
    public void onCreate(SQLiteDatabase db) {

        String CREATE_LOANS_TABLE = "CREATE TABLE " + TABLE_LOANS + "("
                + KEY_ID + " INTEGER PRIMARY KEY AUTOINCREMENT," // 0
                + KEY_NAME + " TEXT," // 1
                + KEY_ADDRESS + " TEXT," // 3
                + KEY_TELEPHONE_NUMBER + " TEXT," // 4
                + KEY_LOAN_AMOUNT + " REAL," // 5
                + KEY_INTEREST_RATE + " REAL," // 6
                + KEY_NO_OF_INSTALLMENTS + " INTEGER," // 7
                + KEY_INTEREST_PERIOD + " TEXT," // 8
                + KEY_LOAN_GIVEN_DATE + " TEXT," // 9
                + KEY_ALLOW_SEND_NOTIFICATION_MESSAGES + " TEXT," // 10
                + KEY_LOAN_STATUS + " TEXT," // 11
                + KEY_PAID_AMOUNT + " REAL," // 12
                + KEY_INSTALLMENT + " REAL," // 13
                + KEY_NO_OF_MISSING_INSTALLMENTS + " INTEGER," // 14
                + KEY_NEXT_INSTALLMENT_DATE + " TEXT," // 15
                + KEY_NEXT_INSTALLMENT + " REAL," // 16
                + KEY_NO_OF_INSTALLMENTS_DID + " INTEGER"// 17
                + ")";

        db.execSQL(CREATE_LOANS_TABLE);
    }

    // Upgrading database
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Drop older table if existed
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_LOANS);
        // Create tables again
        onCreate(db);
    }

    public void addLoan(Loan loan) {
        SQLiteDatabase db = this.getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(KEY_NAME, loan.getName());
        values.put(KEY_TELEPHONE_NUMBER,loan.getTelephoneNumber());
        values.put(KEY_ADDRESS, loan.getAddress());
        values.put(KEY_LOAN_AMOUNT,loan.getLoanAmount());
        values.put(KEY_LOAN_GIVEN_DATE,SIMPLE_DATE_FORMAT.format(loan.getLoanGivenDate()));
        values.put(KEY_INTEREST_RATE, loan.getInterestRate());
        values.put(KEY_NO_OF_INSTALLMENTS,loan.getNoOfInstallments());
        values.put(KEY_INTEREST_PERIOD,loan.getInstallmentPeriod().name());
        values.put(KEY_ALLOW_SEND_NOTIFICATION_MESSAGES,loan.getAllowSendNotificationMessages().name());
        values.put(KEY_LOAN_STATUS,loan.getStatus().name());

        // new columns
        values.put(KEY_NO_OF_MISSING_INSTALLMENTS,0);
        values.put(KEY_PAID_AMOUNT,0.0);
        double installment = (loan.getLoanAmount() * (100 + loan.getInterestRate())/100.0)/loan.getNoOfInstallments();
        values.put(KEY_NEXT_INSTALLMENT,installment);
        values.put(KEY_NO_OF_INSTALLMENTS_DID,0);
        values.put(KEY_INSTALLMENT,installment);

        InstallmentPeriod installmentPeriod = loan.getInstallmentPeriod();
        if(installmentPeriod.name().equals(InstallmentPeriod.DAILY.name())){
            values.put(KEY_NEXT_INSTALLMENT_DATE,SIMPLE_DATE_FORMAT.format(DateUtil.addDays(loan.getLoanGivenDate(),1)));
        }
        else if(installmentPeriod.name().equals(InstallmentPeriod.WEEKLY.name())){
            values.put(KEY_NEXT_INSTALLMENT_DATE,SIMPLE_DATE_FORMAT.format(DateUtil.addDays(loan.getLoanGivenDate(),7)));
        }else{
            values.put(KEY_NEXT_INSTALLMENT_DATE,SIMPLE_DATE_FORMAT.format(DateUtil.addDays(loan.getLoanGivenDate(),30)));
        }

        db.insert(TABLE_LOANS, null, values);
        //2nd argument is String containing nullColumnHack
        db.close(); // Closing database connection
    }

    public Loan getLoanByID(int id) {
        SQLiteDatabase db = this.getReadableDatabase();

        Cursor cursor = db.query(TABLE_LOANS, new String[]{
                        KEY_ID,  //0
                        KEY_NAME, // 1
                        KEY_ADDRESS, // 3
                        KEY_TELEPHONE_NUMBER, // 4
                        KEY_LOAN_AMOUNT, // 5
                        KEY_INTEREST_RATE, // 6
                        KEY_NO_OF_INSTALLMENTS, // 7
                        KEY_INTEREST_PERIOD, // 8
                        KEY_LOAN_GIVEN_DATE, //9
                        KEY_ALLOW_SEND_NOTIFICATION_MESSAGES, // 10
                        KEY_LOAN_STATUS, // 11
                        KEY_PAID_AMOUNT, // 12
                        KEY_INSTALLMENT, // 13
                        KEY_NO_OF_MISSING_INSTALLMENTS, // 14
                        KEY_NEXT_INSTALLMENT_DATE, // 15
                        KEY_NEXT_INSTALLMENT, // 16
                        KEY_NO_OF_INSTALLMENTS_DID // 17

                }, KEY_ID + "=?",
                new String[]{String.valueOf(id)}, null, null, null, null);

        if (cursor != null)
            cursor.moveToFirst();

        try{

            Loan loan = new Loan(cursor.getString(1),
                    Double.parseDouble(cursor.getString(4)),
                    Double.parseDouble(cursor.getString(5)),
                    Integer.parseInt(cursor.getString(6)),
                    SIMPLE_DATE_FORMAT.parse(cursor.getString(8)),
                    InstallmentPeriod.valueOf(cursor.getString(7)),
                    AllowSendNotificationMessagesStatus.valueOf(cursor.getString(9)));

            loan.setId(Integer.parseInt(cursor.getString(0)));
            loan.setTelephoneNumber(cursor.getString(3));
            loan.setAddress(cursor.getString(2));
            loan.setStatus(LoanStatus.valueOf(cursor.getString(10)));


            loan.setPaidAmount(Double.parseDouble(cursor.getString(11)));
            loan.setInstallment(Double.parseDouble(cursor.getString(12)));
            loan.setNoOfMissingInstallments(Integer.parseInt(cursor.getString(13)));
            loan.setNextInstallmentDate(SIMPLE_DATE_FORMAT.parse(cursor.getString(14)));
            loan.setNextInstallment(Double.parseDouble(cursor.getString(15)));
            loan.setNoOfInstallmentsDid(Integer.parseInt(cursor.getString(16)));
            return loan;

        }catch (ParseException e){
            return null;
        }
    }


    public List<Loan> getLoansByStatus(LoanStatus loanStatus) {
        List<Loan> loans = new ArrayList<>();
        String selectQuery = "SELECT  * FROM " + TABLE_LOANS + " WHERE TRIM(status) = '" + loanStatus.name().trim() +"'";
        SQLiteDatabase db = this.getWritableDatabase();
        Cursor cursor = db.rawQuery(selectQuery, null);

        // looping through all rows and adding to list
        if (cursor.moveToFirst()) {
            do {

                try{
                    Loan loan = new Loan(cursor.getString(1),
                            Double.parseDouble(cursor.getString(4)),
                            Double.parseDouble(cursor.getString(5)),
                            Integer.parseInt(cursor.getString(6)),
                            SIMPLE_DATE_FORMAT.parse(cursor.getString(8)),
                            InstallmentPeriod.valueOf(cursor.getString(7)),
                            AllowSendNotificationMessagesStatus.valueOf(cursor.getString(9)));

                    loan.setId(Integer.parseInt(cursor.getString(0)));
                    loan.setTelephoneNumber(cursor.getString(3));
                    loan.setAddress(cursor.getString(2));
                    loan.setStatus(LoanStatus.valueOf(cursor.getString(10)));


                    loan.setPaidAmount(Double.parseDouble(cursor.getString(11)));
                    loan.setInstallment(Double.parseDouble(cursor.getString(12)));
                    loan.setNoOfMissingInstallments(Integer.parseInt(cursor.getString(13)));
                    loan.setNextInstallmentDate(SIMPLE_DATE_FORMAT.parse(cursor.getString(14)));
                    loan.setNextInstallment(Double.parseDouble(cursor.getString(15)));
                    loan.setNoOfInstallmentsDid(Integer.parseInt(cursor.getString(16)));
                    loans.add(loan);
                }catch (ParseException e){

                }

            } while (cursor.moveToNext());
        }

        // return loan list
        return loans;
    }


//    public int updateContact(Contact contact) {
//        SQLiteDatabase db = this.getWritableDatabase();
//
//        ContentValues values = new ContentValues();
//        values.put(KEY_NAME, contact.getName());
//        values.put(KEY_PH_NO, contact.getPhoneNumber());
//
//        // updating row
//        return db.update(TABLE_CONTACTS, values, KEY_ID + " = ?",
//                new String[] { String.valueOf(contact.getID()) });
//    }

    public int updateDebtorDetails(int id,String name,String telephoneNumber,String address){
        SQLiteDatabase db = this.getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(KEY_NAME,name);
        values.put(KEY_TELEPHONE_NUMBER,telephoneNumber);
        values.put(KEY_ADDRESS,address);

        // updating row
        return db.update(TABLE_LOANS, values, KEY_ID + " = ?",
                new String[] { String.valueOf(id) });
    }

    public int paid(Loan loan,byte status){
        SQLiteDatabase db = this.getWritableDatabase();

        ContentValues values = new ContentValues();

        switch (status){
            case 11:
            case 13:
            case 14:
            case 15:
                values.put(KEY_PAID_AMOUNT,loan.getPaidAmount());
                values.put(KEY_NEXT_INSTALLMENT_DATE,SIMPLE_DATE_FORMAT.format(loan.getNextInstallmentDate()));
                values.put(KEY_NEXT_INSTALLMENT,loan.getNextInstallment());
                values.put(KEY_NO_OF_INSTALLMENTS_DID,loan.getNoOfInstallmentsDid());
                values.put(KEY_NO_OF_MISSING_INSTALLMENTS,loan.getNoOfMissingInstallments());
                break;
            case 12:
            case 21:
                values.put(KEY_LOAN_STATUS,loan.getStatus().name());
                break;
            case 22:
                values.put(KEY_LOAN_STATUS,loan.getStatus().name());
                values.put(KEY_PAID_AMOUNT,loan.getPaidAmount());
                break;
            case 31:
                values.put(KEY_NEXT_INSTALLMENT_DATE,SIMPLE_DATE_FORMAT.format(loan.getNextInstallmentDate()));
                values.put(KEY_NEXT_INSTALLMENT,loan.getNextInstallment());
                values.put(KEY_NO_OF_MISSING_INSTALLMENTS,loan.getNoOfMissingInstallments());
                break;

        }

        // updating row
        return db.update(TABLE_LOANS, values, KEY_ID + " = ?",
                new String[] { String.valueOf(loan.getId()) });
    }


    public void deleteLoan(int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_LOANS, KEY_ID + " = ?",
                new String[] { String.valueOf(id) });
        db.close();
    }

//    // Getting contacts Count
//    public int getContactsCountCompleted() {
//        String countQuery = "SELECT  * FROM " + TABLE_LOANS;
//        SQLiteDatabase db = this.getReadableDatabase();
//        Cursor cursor = db.rawQuery(countQuery, null);
//        cursor.close();
//
//        // return count
//        return cursor.getCount();
//    }

}
