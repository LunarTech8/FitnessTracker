package com.romanbrunner.apps.fitnesstracker.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import com.romanbrunner.apps.fitnesstracker.model.ExerciseInfo;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;


@Entity(tableName = "exerciseInfo")
public class ExerciseInfoEntity implements ExerciseInfo
{
    // --------------------
    // Data code
    // --------------------

    public static final String NEW_EXERCISE_NAME_PREFIX = "NewExerciseName";
    public static final String PICTURES_DIRECTORY = "exercise_pictures";
    public static final String PICTURES_DELIMITER = ";";


    // --------------------
    // Functional code
    // --------------------

    @PrimaryKey @NonNull private String name = "";
    private String token;
    private String remarks;
    private String pictures;

    @Override
    public @NonNull String getName()
    {
        return name;
    }

    @Override
    public String getToken()
    {
        return token;
    }

    @Override
    public String getRemarks()
    {
        return remarks;
    }

    @Override
    public String getPictures()
    {
        return pictures;
    }

    @Override
    public void setName(@NonNull String name)
    {
        this.name = name;
    }

    @Override
    public void setToken(String token)
    {
        this.token = token;
    }

    @Override
    public void setRemarks(String remarks)
    {
        this.remarks = remarks;
    }

    @Override
    public void setPictures(String pictures)
    {
        this.pictures = pictures;
    }

    ExerciseInfoEntity() {}
    @Ignore
    public ExerciseInfoEntity(@NonNull String name)
    {
        this.name = name;
        token = "";
        remarks = "";
    }

    public void addPicture(String pictureName)
    {
        final List<String> pictureList = pictures2List(pictures);
        pictureList.add(pictureName);
        pictures = String.join(PICTURES_DELIMITER, pictureList);
    }

    public void removePicture(String pictureName)
    {
        final List<String> pictureList = pictures2List(pictures);
        pictureList.remove(pictureName);
        pictures = String.join(PICTURES_DELIMITER, pictureList);
    }

    public static List<String> pictures2List(final String pictures)
    {
        return pictures == null || pictures.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(pictures.split(PICTURES_DELIMITER)));
    }

    public static File pictureName2File(final File filesDirectory, final String pictureName)
    {
        return new File(new File(filesDirectory, PICTURES_DIRECTORY), pictureName);
    }

    /* Stored pictures take precedence over equally named pictures bundled with the app. */
    public static InputStream openPicture(final Context context, final String pictureName) throws IOException
    {
        final File pictureFile = pictureName2File(context.getFilesDir(), pictureName);
        return pictureFile.exists() ? new FileInputStream(pictureFile) : context.getAssets().open(PICTURES_DIRECTORY + File.separator + pictureName);
    }

    public static boolean isContentTheSame(ExerciseInfo exerciseInfoA, ExerciseInfo exerciseInfoB)
    {
        return Objects.equals(exerciseInfoA.getName(), exerciseInfoB.getName())
            && Objects.equals(exerciseInfoA.getToken(), exerciseInfoB.getToken())
            && Objects.equals(exerciseInfoA.getRemarks(), exerciseInfoB.getRemarks())
            && Objects.equals(exerciseInfoA.getPictures(), exerciseInfoB.getPictures());
    }
}