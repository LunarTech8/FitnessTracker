package com.romanbrunner.apps.fitnesstracker.model;


public interface ExerciseInfo
{
    String getName();
    String getToken();
    String getRemarks();
    String getPictures();

    void setName(String name);
    void setToken(String token);
    void setRemarks(String remarks);
    void setPictures(String pictures);
}