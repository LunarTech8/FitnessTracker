package com.romanbrunner.apps.fitnesstracker.database;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.romanbrunner.apps.fitnesstracker.model.ExerciseSide;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;


public class DatabaseJson
{
    // --------------------
    // Data code
    // --------------------

    private static final int FORMAT_VERSION = 1;
    private static final int INDENT_SPACES = 2;
    private static final String KEY_FORMAT_VERSION = "formatVersion";
    private static final String KEY_EXERCISE_INFO = "exerciseInfo";
    private static final String KEY_WORKOUT_UNITS = "workoutUnits";
    private static final String KEY_EXERCISE_SETS = "exerciseSets";
    private static final String KEY_ID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_REMARKS = "remarks";
    private static final String KEY_PICTURES = "pictures";
    private static final String KEY_DATE = "date";
    private static final String KEY_STUDIO = "studio";
    private static final String KEY_DESCRIPTION = "description";
    private static final String KEY_EXERCISE_NAMES = "exerciseNames";
    private static final String KEY_WORKOUT_UNIT_ID = "workoutUnitId";
    private static final String KEY_EXERCISE_INFO_NAME = "exerciseInfoName";
    private static final String KEY_REPEATS = "repeats";
    private static final String KEY_WEIGHT = "weight";
    private static final String KEY_SIDE = "side";
    private static final String KEY_DONE = "done";


    // --------------------
    // Functional code
    // --------------------

    public static class Content
    {
        final List<ExerciseInfoEntity> exerciseInfo;
        final List<WorkoutUnitEntity> workoutUnits;
        final List<ExerciseSetEntity> exerciseSets;

        Content(@NonNull List<ExerciseInfoEntity> exerciseInfo, @NonNull List<WorkoutUnitEntity> workoutUnits, @NonNull List<ExerciseSetEntity> exerciseSets)
        {
            this.exerciseInfo = exerciseInfo;
            this.workoutUnits = workoutUnits;
            this.exerciseSets = exerciseSets;
        }
    }

    private static @Nullable String getNullableString(@NonNull JSONObject json, @NonNull String key) throws JSONException
    {
        return json.isNull(key) ? null : json.getString(key);
    }

    private static @Nullable Long getNullableLong(@NonNull JSONObject json, @NonNull String key) throws JSONException
    {
        return json.isNull(key) ? null : (Long)json.getLong(key);
    }

    private static JSONObject exerciseInfo2Json(@NonNull ExerciseInfoEntity exerciseInfo) throws JSONException
    {
        return new JSONObject()
            .put(KEY_NAME, exerciseInfo.getName())
            .put(KEY_TOKEN, exerciseInfo.getToken())
            .put(KEY_REMARKS, exerciseInfo.getRemarks())
            .put(KEY_PICTURES, exerciseInfo.getPictures());
    }

    private static JSONObject workoutUnit2Json(@NonNull WorkoutUnitEntity workoutUnit) throws JSONException
    {
        return new JSONObject()
            .put(KEY_ID, workoutUnit.getId())
            .put(KEY_DATE, DateConverter.toTimestamp(workoutUnit.getDate()))
            .put(KEY_STUDIO, workoutUnit.getStudio())
            .put(KEY_NAME, workoutUnit.getName())
            .put(KEY_DESCRIPTION, workoutUnit.getDescription())
            .put(KEY_EXERCISE_NAMES, workoutUnit.getExerciseNames());
    }

    private static JSONObject exerciseSet2Json(@NonNull ExerciseSetEntity exerciseSet) throws JSONException
    {
        return new JSONObject()
            .put(KEY_ID, exerciseSet.getId())
            .put(KEY_WORKOUT_UNIT_ID, exerciseSet.getWorkoutUnitId())
            .put(KEY_EXERCISE_INFO_NAME, exerciseSet.getExerciseInfoName())
            .put(KEY_REPEATS, exerciseSet.getRepeats())
            .put(KEY_WEIGHT, exerciseSet.getWeight())
            .put(KEY_SIDE, exerciseSet.getSide().name())
            .put(KEY_DONE, exerciseSet.isDone());
    }

    private static ExerciseInfoEntity json2ExerciseInfo(@NonNull JSONObject json) throws JSONException
    {
        final ExerciseInfoEntity exerciseInfo = new ExerciseInfoEntity(json.getString(KEY_NAME));
        exerciseInfo.setToken(getNullableString(json, KEY_TOKEN));
        exerciseInfo.setRemarks(getNullableString(json, KEY_REMARKS));
        exerciseInfo.setPictures(getNullableString(json, KEY_PICTURES));
        // Picture names are used as file names and must not point outside of the pictures directory:
        if (ExerciseInfoEntity.pictures2List(exerciseInfo.getPictures()).stream().anyMatch(pictureName -> !new File(pictureName).getName().equals(pictureName)))
        {
            throw new JSONException("Invalid picture name in " + exerciseInfo.getPictures());
        }
        return exerciseInfo;
    }

    private static WorkoutUnitEntity json2WorkoutUnit(@NonNull JSONObject json) throws JSONException
    {
        final Date date = DateConverter.toDate(getNullableLong(json, KEY_DATE));
        final WorkoutUnitEntity workoutUnit = new WorkoutUnitEntity(json.getString(KEY_STUDIO), json.getString(KEY_NAME), getNullableString(json, KEY_DESCRIPTION), getNullableString(json, KEY_EXERCISE_NAMES), date);
        workoutUnit.setId(json.getLong(KEY_ID));
        return workoutUnit;
    }

    private static ExerciseSetEntity json2ExerciseSet(@NonNull JSONObject json) throws JSONException
    {
        final ExerciseSetEntity exerciseSet = new ExerciseSetEntity(getNullableLong(json, KEY_WORKOUT_UNIT_ID), getNullableString(json, KEY_EXERCISE_INFO_NAME), json.getInt(KEY_REPEATS), (float)json.getDouble(KEY_WEIGHT), ExerciseSide.valueOf(json.getString(KEY_SIDE)));
        exerciseSet.setId(json.getInt(KEY_ID));
        exerciseSet.setDone(json.getBoolean(KEY_DONE));
        return exerciseSet;
    }

    /* Has to be called inside of a transaction to get a consistent snapshot. */
    public static Content loadContent(@NonNull AppDatabase database)
    {
        return new Content(database.exerciseInfoDao().loadAllSync(), database.workoutUnitDao().loadAllSync(), database.exerciseSetDao().loadAllSync());
    }

    static String content2Json(@NonNull Content content) throws JSONException
    {
        final JSONArray exerciseInfoArray = new JSONArray();
        for (ExerciseInfoEntity exerciseInfo : content.exerciseInfo)
        {
            exerciseInfoArray.put(exerciseInfo2Json(exerciseInfo));
        }
        final JSONArray workoutUnitArray = new JSONArray();
        for (WorkoutUnitEntity workoutUnit : content.workoutUnits)
        {
            workoutUnitArray.put(workoutUnit2Json(workoutUnit));
        }
        final JSONArray exerciseSetArray = new JSONArray();
        for (ExerciseSetEntity exerciseSet : content.exerciseSets)
        {
            exerciseSetArray.put(exerciseSet2Json(exerciseSet));
        }
        return new JSONObject()
            .put(KEY_FORMAT_VERSION, FORMAT_VERSION)
            .put(KEY_EXERCISE_INFO, exerciseInfoArray)
            .put(KEY_WORKOUT_UNITS, workoutUnitArray)
            .put(KEY_EXERCISE_SETS, exerciseSetArray)
            .toString(INDENT_SPACES);
    }

    static Content json2Content(@NonNull String jsonText) throws JSONException
    {
        final JSONObject json = new JSONObject(jsonText);
        if (json.getInt(KEY_FORMAT_VERSION) != FORMAT_VERSION) { throw new JSONException("Unsupported format version"); }
        final JSONArray exerciseInfoArray = json.getJSONArray(KEY_EXERCISE_INFO);
        final List<ExerciseInfoEntity> exerciseInfoList = new ArrayList<>(exerciseInfoArray.length());
        for (int i = 0; i < exerciseInfoArray.length(); i++)
        {
            exerciseInfoList.add(json2ExerciseInfo(exerciseInfoArray.getJSONObject(i)));
        }
        final JSONArray workoutUnitArray = json.getJSONArray(KEY_WORKOUT_UNITS);
        final List<WorkoutUnitEntity> workoutUnits = new ArrayList<>(workoutUnitArray.length());
        for (int i = 0; i < workoutUnitArray.length(); i++)
        {
            workoutUnits.add(json2WorkoutUnit(workoutUnitArray.getJSONObject(i)));
        }
        final JSONArray exerciseSetArray = json.getJSONArray(KEY_EXERCISE_SETS);
        final List<ExerciseSetEntity> exerciseSets = new ArrayList<>(exerciseSetArray.length());
        for (int i = 0; i < exerciseSetArray.length(); i++)
        {
            exerciseSets.add(json2ExerciseSet(exerciseSetArray.getJSONObject(i)));
        }
        return new Content(exerciseInfoList, workoutUnits, exerciseSets);
    }

    /* Has to be called inside of a transaction so that invalid data leaves the database unchanged. */
    static void replaceContent(@NonNull AppDatabase database, @NonNull Content content) throws JSONException
    {
        // The order is required by the foreign keys:
        database.exerciseSetDao().deleteAll();
        database.workoutUnitDao().deleteAll();
        database.exerciseInfoDao().deleteAll();
        database.exerciseInfoDao().insert(content.exerciseInfo);
        database.workoutUnitDao().insert(content.workoutUnits);
        database.exerciseSetDao().insert(content.exerciseSets);
        // The newest workout unit becomes the current one, which can't be loaded without exercise sets:
        if (database.exerciseSetDao().countOfNewestWorkoutUnitSync() == 0) { throw new JSONException("Newest workout unit has no exercise sets"); }
    }
}
