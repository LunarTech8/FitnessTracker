package com.romanbrunner.apps.fitnesstracker.model;


public enum ExerciseSide
{
    BOTH, LEFT, RIGHT;

    public ExerciseSide next()
    {
        return values()[(ordinal() + 1) % values().length];
    }
}
