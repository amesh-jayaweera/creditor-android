package com.example.creditor.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;

public class Validator {

    public static boolean isFloat(String text){
        return  text.matches("[+-]?([0-9]*[.])?[0-9]+");
    }

    public static boolean isNumber(String text){
        return text.matches("\\d+");
    }

    public static boolean isDate(String text){

        if(text.matches("\\d{4}-\\d{2}-\\d{2}")){
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
            try {
                format.parse(text);
                return true;
            }
            catch(ParseException e){
                return false;
            }
        }
        return false;
    }

    public static boolean isContactNumber(String text){
        return text.matches("\\d{10}");
    }
}
