package com.romanbrunner.apps.fitnesstracker.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.databinding.BindingAdapter;
import androidx.databinding.InverseBindingAdapter;
import androidx.databinding.InverseMethod;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;


public class BindingAdapters
{
    // --------------------
    // Data code
    // --------------------

    private static final SimpleDateFormat DATETIME_FORMAT = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY);
    private static final float POUNDS_PER_KILOGRAM = 2.20462F;
    private static final float POUNDS_DISPLAY_STEPS_PER_POUND = 10F;  // Pounds are displayed rounded to one decimal place
    private static final String TEXT_2_WEIGHT_METHOD_NAME = "text2Weight";


    // --------------------
    // Functional code
    // --------------------

    @BindingAdapter("visibleGone")
    public static void showHide(View view, boolean show)
    {
        view.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /* Converts a stored weight (kg) into its displayed text, storedWeight is only needed by the inverse method which requires matching parameters. */
    @InverseMethod(TEXT_2_WEIGHT_METHOD_NAME)
    public static String weight2Text(boolean isWeightUnitLbs, float storedWeight, float weight)
    {
        return String.valueOf(isWeightUnitLbs ? Math.round(weight * POUNDS_PER_KILOGRAM * POUNDS_DISPLAY_STEPS_PER_POUND) / POUNDS_DISPLAY_STEPS_PER_POUND : weight);
    }

    public static float text2Weight(boolean isWeightUnitLbs, float storedWeight, String text)
    {
        if (text.equals(weight2Text(isWeightUnitLbs, storedWeight, storedWeight))) { return storedWeight; }  // Unedited text keeps the exact stored weight instead of its rounded display value
        try
        {
            final float weight = Float.parseFloat(text);
            return isWeightUnitLbs ? weight / POUNDS_PER_KILOGRAM : weight;
        }
        catch (NumberFormatException exception)
        {
            return 0.0F;
        }
    }

    @BindingAdapter("android:text")
    public static void setInt(TextView view, int value)
    {
        view.setText(String.valueOf(value));
    }

    @InverseBindingAdapter(attribute = "android:text")
    public static int getInt(TextView view)
    {
        String num = view.getText().toString();
        if(num.isEmpty())
        {
            return 0;
        }
        try
        {
            return Integer.parseInt(num);
        }
        catch (NumberFormatException e)
        {
            return 0;
        }
    }

    @BindingAdapter("android:text")
    public static void setDate(TextView view, Date value)
    {
        if (value == null)
        {
            return;
        }
        view.setText(DATETIME_FORMAT.format(value));
    }

    @InverseBindingAdapter(attribute = "android:text")
    public static Date getDate(TextView view)
    {
        String dateString = view.getText().toString();
        if(dateString.isEmpty())
        {
            return null;
        }
        try
        {
            return DATETIME_FORMAT.parse(dateString);
        }
        catch (ParseException e)
        {
            return null;
        }
    }

    @BindingAdapter("android:layout_marginStart")
    public static void setLayoutMarginStart(View view, float marginStart)
    {
        ViewGroup.MarginLayoutParams layoutParams = (ViewGroup.MarginLayoutParams)view.getLayoutParams();
        layoutParams.setMarginStart((int)marginStart);
        view.setLayoutParams(layoutParams);
    }
}