package com.romanbrunner.apps.fitnesstracker.model;


public interface ExerciseSet
{
    int getId();
    Long getWorkoutUnitId();
    String getExerciseInfoName();
    int getRepeats();
    float getWeight();
    ExerciseSide getSide();
    boolean isDone();

    void setId(int id);
    void setWorkoutUnitId(Long workoutUnitId);
    void setExerciseInfoName(String exerciseInfoName);
    void setRepeats(int repeats);
    void setWeight(float weight);
    void setSide(ExerciseSide side);
    void setDone(boolean done);
}