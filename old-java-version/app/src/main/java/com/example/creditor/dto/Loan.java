package com.example.creditor.dto;

import com.example.creditor.util.AllowSendNotificationMessagesStatus;
import com.example.creditor.util.InstallmentPeriod;
import com.example.creditor.util.LoanStatus;

import java.util.Date;

public class Loan {

    private int id;
    private String name;
    private String telephoneNumber;
    private String address;
    private double loanAmount;
    private double interestRate;
    private int noOfInstallments;
    private Date loanGivenDate;
    private InstallmentPeriod installmentPeriod;
    private AllowSendNotificationMessagesStatus allowSendNotificationMessages;
    private LoanStatus status;
    private double paidAmount;
    private double installment;
    private int noOfMissingInstallments;
    private Date nextInstallmentDate;
    private double nextInstallment;
    private int noOfInstallmentsDid;

    public Loan() {
    }

    public Loan(String name, double loanAmount, double interestRate, int noOfInstallments, Date loanGivenDate, InstallmentPeriod installmentPeriod, AllowSendNotificationMessagesStatus allowSendNotificationMessages) {
        this.name = name;
        this.loanAmount = loanAmount;
        this.interestRate = interestRate;
        this.noOfInstallments = noOfInstallments;
        this.loanGivenDate = loanGivenDate;
        this.installmentPeriod = installmentPeriod;
        this.allowSendNotificationMessages = allowSendNotificationMessages;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTelephoneNumber() {
        return telephoneNumber;
    }

    public void setTelephoneNumber(String telephoneNumber) {
        this.telephoneNumber = telephoneNumber;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public double getLoanAmount() {
        return loanAmount;
    }

    public void setLoanAmount(double loanAmount) {
        this.loanAmount = loanAmount;
    }

    public double getInterestRate() {
        return interestRate;
    }

    public void setInterestRate(double interestRate) {
        this.interestRate = interestRate;
    }

    public int getNoOfInstallments() {
        return noOfInstallments;
    }

    public void setNoOfInstallments(int noOfInstallments) {
        this.noOfInstallments = noOfInstallments;
    }

    public Date getLoanGivenDate() {
        return loanGivenDate;
    }

    public void setLoanGivenDate(Date loanGivenDate) {
        this.loanGivenDate = loanGivenDate;
    }

    public InstallmentPeriod getInstallmentPeriod() {
        return installmentPeriod;
    }

    public void setInstallmentPeriod(InstallmentPeriod installmentPeriod) {
        this.installmentPeriod = installmentPeriod;
    }

    public AllowSendNotificationMessagesStatus getAllowSendNotificationMessages() {
        return allowSendNotificationMessages;
    }

    public void setAllowSendNotificationMessages(AllowSendNotificationMessagesStatus allowSendNotificationMessages) {
        this.allowSendNotificationMessages = allowSendNotificationMessages;
    }

    public LoanStatus getStatus() {
        return status;
    }

    public void setStatus(LoanStatus status) {
        this.status = status;
    }

    public double getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(double paidAmount) {
        this.paidAmount = paidAmount;
    }

    public double getInstallment() {
        return installment;
    }

    public void setInstallment(double installment) {
        this.installment = installment;
    }

    public int getNoOfMissingInstallments() {
        return noOfMissingInstallments;
    }

    public void setNoOfMissingInstallments(int noOfMissingInstallments) {
        this.noOfMissingInstallments = noOfMissingInstallments;
    }

    public Date getNextInstallmentDate() {
        return nextInstallmentDate;
    }

    public void setNextInstallmentDate(Date nextInstallmentDate) {
        this.nextInstallmentDate = nextInstallmentDate;
    }

    public double getNextInstallment() {
        return nextInstallment;
    }

    public void setNextInstallment(double nextInstallment) {
        this.nextInstallment = nextInstallment;
    }

    public int getNoOfInstallmentsDid() {
        return noOfInstallmentsDid;
    }

    public void setNoOfInstallmentsDid(int noOfInstallmentsDid) {
        this.noOfInstallmentsDid = noOfInstallmentsDid;
    }
}
