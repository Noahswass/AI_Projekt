package com.example.AI_Projekt.web;

public final class RequestParams {
    private RequestParams() {

    }

    public static Integer toInteger(String s) {
       if (s == null || s.isBlank())
           return null;
       try {
           return Integer.valueOf(s.trim());
       } catch (NumberFormatException ex) {
           return null;
       }
    }
}
