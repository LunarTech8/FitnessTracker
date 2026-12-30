package com.romanbrunner.apps.fitnesstracker.viewmodels;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.romanbrunner.apps.fitnesstracker.BasicApp;
import com.romanbrunner.apps.fitnesstracker.DataRepository;
import com.romanbrunner.apps.fitnesstracker.database.DatabaseTransfer;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseInfoEntity;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseSetEntity;
import com.romanbrunner.apps.fitnesstracker.database.WorkoutUnitEntity;
import com.romanbrunner.apps.fitnesstracker.ui.MainActivity;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;


public class MainViewModel extends AndroidViewModel
{
    // --------------------
    // Functional code
    // --------------------

    private final DataRepository repository;
    private final MediatorLiveData<WorkoutUnitEntity> observableWorkoutUnit;

    public enum DebugLogMode
    {
        OBSERVED_UNIT_AND_SETS,
        STORED_UNITS_AND_SETS,
        LAST_STORED_UNIT_AND_SETS,
        OBSERVED_AND_STORED_UNITS_AND_SETS,
        CURRENT_EXERCISE_INFO,
        OBSERVED_UNIT,
        STORED_UNITS,
        OBSERVED_AND_STORED_UNITS;

        public DebugLogMode getNext()
        {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private interface BackgroundTask
    {
        void run() throws Exception;
    }

    public MainViewModel(Application application)
    {
        super(application);
        repository = ((BasicApp)application).getRepository();
        observableWorkoutUnit = new MediatorLiveData<>();
        // Set null by default until we get data from the database:
        observableWorkoutUnit.setValue(null);
        // Observe the changes from the database and forward them:
        observableWorkoutUnit.addSource(repository.getCurrentWorkoutUnit(), observableWorkoutUnit::postValue);
    }

    private void printExerciseInfoData(@Nullable List<ExerciseInfoEntity> exerciseInfoList)
    {
        if (exerciseInfoList == null)
        {
            Log.i("printExerciseInfoData", "No exercise info");
            return;
        }
        for (ExerciseInfoEntity exercise : exerciseInfoList)
        {
            Log.i("printExerciseInfoData", "ExerciseInfo -> Name: " + exercise.getName() + ", ");
            Log.i("printExerciseInfoData", "Token: " + exercise.getToken() + ", ");
            Log.i("printExerciseInfoData", "Remarks: " + exercise.getRemarks() + "\n");
        }
    }

    private void printWorkoutUnitsData(@Nullable List<WorkoutUnitEntity> workoutUnits)
    {
        if (workoutUnits == null)
        {
            Log.i("printWorkoutUnitsData", "No workout units");
            return;
        }
        for (WorkoutUnitEntity workout : workoutUnits)
        {
            Log.i("printWorkoutUnitsData", "WorkoutUnit -> Date: " + workout.getDate() + ", ");
            Log.i("printWorkoutUnitsData", "Studio: " + workout.getStudio() + ", ");
            Log.i("printWorkoutUnitsData", "Name: " + workout.getName() + ", ");
            Log.i("printWorkoutUnitsData", "Description: " + workout.getDescription() + ", ");
            Log.i("printWorkoutUnitsData", "ExerciseInfoNames: " + workout.getExerciseNames() + "\n");
        }
    }

    private void printExerciseSetsData(@Nullable List<ExerciseSetEntity> exerciseSets)
    {
        if (exerciseSets == null)
        {
            Log.i("printExerciseSetsData", "No exercise sets");
            return;
        }
        for (ExerciseSetEntity exercise : exerciseSets)
        {
            Log.i("printExerciseSetsData", "ExerciseSet -> Id: " + exercise.getId() + ", ");
            Log.i("printExerciseSetsData", "Workout unit ID: " + exercise.getWorkoutUnitId() + ", ");
            Log.i("printExerciseSetsData", "ExerciseInfoName: " + exercise.getExerciseInfoName() + ", ");
            Log.i("printExerciseSetsData", "Repeats: " + exercise.getRepeats() + ", ");
            Log.i("printExerciseSetsData", "Weight: " + exercise.getWeight() + ", ");
            Log.i("printExerciseSetsData", "Side: " + exercise.getSide() + ", ");
            Log.i("printExerciseSetsData", "Done: " + exercise.isDone() + "\n");
        }
    }

    private void printObservedWorkoutUnit(boolean isWithExerciseSets)
    {
        DataRepository.executeOnceForLiveData(observableWorkoutUnit, workoutUnit ->
        {
            assert workoutUnit != null : "object cannot be null";
            Log.i("printObservedWorkoutUnit", "Observed workout unit:");
            printWorkoutUnitsData(Collections.singletonList(workoutUnit));
            if (!isWithExerciseSets) { return; }
            DataRepository.executeOnceForLiveData(repository.getExerciseSets(workoutUnit), exerciseSets ->
            {
                Log.i("printObservedWorkoutUnit", "Observed exercise sets:");
                printExerciseSetsData(exerciseSets);
            });
        });
    }

    private void printStoredWorkoutUnits()
    {
        DataRepository.executeOnceForLiveData(repository.getAllWorkoutUnits(), workoutUnits ->
        {
            Log.i("printStoredWorkoutUnits", "Stored workout units:");
            printWorkoutUnitsData(workoutUnits);
        });
    }

    private void printStoredExerciseSets()
    {
        DataRepository.executeOnceForLiveData(repository.getAllExerciseSets(), exerciseSets ->
        {
            Log.i("printStoredExerciseSets", "Stored exercise sets:");
            printExerciseSetsData(exerciseSets);
        });
    }

    private void printLastStoredWorkoutUnit()
    {
        DataRepository.executeOnceForLiveData(repository.getLastWorkoutUnit(), workoutUnit ->
        {
            assert workoutUnit != null : "object cannot be null";
            Log.i("printLastStoredWorkoutUnit", "Last stored workout unit:");
            printWorkoutUnitsData(Collections.singletonList(workoutUnit));
            DataRepository.executeOnceForLiveData(repository.getExerciseSets(workoutUnit), exerciseSets ->
            {
                Log.i("printLastStoredWorkoutUnit", "Last stored exercise sets:");
                printExerciseSetsData(exerciseSets);
            });
        });
    }

    private void printCurrentExerciseInfo()
    {
        DataRepository.executeOnceForLiveData(observableWorkoutUnit, workoutUnit ->
        {
            assert workoutUnit != null : "object cannot be null";
            DataRepository.executeOnceForLiveData(repository.getExerciseSets(workoutUnit), exerciseSetList ->
            {
                assert exerciseSetList != null : "object cannot be null";
                DataRepository.executeOnceForLiveData(getExerciseInfo(exerciseSetList), exerciseInfo ->
                {
                    Log.i("printCurrentExerciseInfo", "Current exercise info:");
                    printExerciseInfoData(exerciseInfo);
                });
            });
        });
    }

    public LiveData<List<ExerciseInfoEntity>> getExerciseInfo(List<ExerciseSetEntity> exerciseSetList)
    {
        final Set<String> exerciseInfoNames = new HashSet<>();
        for (ExerciseSetEntity exerciseSet: exerciseSetList)
        {
            exerciseInfoNames.add(exerciseSet.getExerciseInfoName());
        }
        return repository.getExerciseInfo(exerciseInfoNames);
    }

    public LiveData<List<ExerciseInfoEntity>> getAllExerciseInfo()
    {
        return repository.getAllExerciseInfo();
    }

    public LiveData<List<ExerciseSetEntity>> getTemplateExerciseSets(String exerciseInfoName)
    {
        return repository.getTemplateExerciseSets(exerciseInfoName);
    }

    public LiveData<List<ExerciseInfoEntity>> getExerciseInfoByNames(Set<String> names)
    {
        return repository.getExerciseInfo(names);
    }

    public void removeExerciseCompletely(String exerciseInfoName)
    {
        repository.removeExerciseCompletely(exerciseInfoName);
    }

    public LiveData<WorkoutUnitEntity> getCurrentWorkoutUnit()
    {
        return observableWorkoutUnit;
    }

    public LiveData<WorkoutUnitEntity> getNewestWorkoutUnit()
    {
        return repository.getNewestWorkoutUnit();
    }
    public LiveData<WorkoutUnitEntity> getNewestWorkoutUnit(String studio)
    {
        return repository.getNewestWorkoutUnit(studio);
    }
    public LiveData<WorkoutUnitEntity> getNewestWorkoutUnit(String studio, String name)
    {
        return repository.getNewestWorkoutUnit(studio, name);
    }

    public LiveData<WorkoutUnitEntity> getLastWorkoutUnit()
    {
        return repository.getLastWorkoutUnit();
    }

    public LiveData<List<WorkoutUnitEntity>> getAllWorkoutUnits()
    {
        return repository.getAllWorkoutUnits();
    }

    public LiveData<List<WorkoutUnitEntity>> getAllDatedWorkoutUnits()
    {
        return repository.getAllDatedWorkoutUnits();
    }

    public LiveData<List<WorkoutUnitEntity>> getAllWorkoutUnits(String studio)
    {
        return repository.getAllWorkoutUnits(studio);
    }
    public LiveData<List<WorkoutUnitEntity>> getAllWorkoutUnits(String studio, String name)
    {
        return repository.getAllWorkoutUnits(studio, name);
    }

    public LiveData<List<ExerciseSetEntity>> getExerciseSets(WorkoutUnitEntity workoutUnit)
    {
        return repository.getExerciseSets(workoutUnit);
    }

    public void storeExerciseInfo(final List<ExerciseInfoEntity> exerciseInfo)
    {
        repository.storeExerciseInfo(exerciseInfo);
    }

    public void finishWorkout(@NonNull WorkoutUnitEntity oldWorkoutUnit, @NonNull List<ExerciseSetEntity> oldExerciseSets)
    {
        repository.finishWorkout(oldWorkoutUnit, oldExerciseSets);
    }

    public void changeWorkout(@NonNull WorkoutUnitEntity baseWorkoutUnit)
    {
        repository.changeWorkout(baseWorkoutUnit);
    }

    public void storeWorkout(@NonNull WorkoutUnitEntity workoutUnit, @NonNull List<ExerciseSetEntity> exerciseSets)
    {
        repository.storeWorkout(workoutUnit, exerciseSets);
    }

    private static CompletableFuture<Void> runInBackground(@NonNull BackgroundTask task)
    {
        return CompletableFuture.runAsync(() ->
        {
            try
            {
                task.run();
            }
            catch (Exception exception)
            {
                throw new CompletionException(exception);
            }
        });
    }

    /* Collects everything to transfer in temporary files, the target of the transfer stays unchanged. */
    public CompletableFuture<Void> prepareTransfer(@NonNull DatabaseTransfer transfer)
    {
        return transfer.isExport()
            ? repository.loadDatabaseContent().thenCompose(content -> runInBackground(() -> transfer.prepareExport(content)))
            : runInBackground(transfer::prepareImport);
    }

    public CompletableFuture<Void> finishTransfer(@NonNull DatabaseTransfer transfer)
    {
        return transfer.isExport()
            ? runInBackground(transfer::writeTarget)
            : repository.importDatabase(transfer).thenRunAsync(repository::reloadCurrentWorkoutUnit, getApplication().getMainExecutor());
    }

    public void discardTransfer(@NonNull DatabaseTransfer transfer)
    {
        runInBackground(transfer::discard).exceptionally((Throwable exception) ->
        {
            Log.e("discardTransfer", "Could not remove all files of the transfer", exception);
            return null;
        });
    }

    public void printDebugLog()
    {
        Log.i("printDebugLog", "--- DEBUG LOG (" + MainActivity.debugLogMode + ") ---");
        switch (MainActivity.debugLogMode)
        {
            case OBSERVED_UNIT_AND_SETS:
                printObservedWorkoutUnit(true);
                break;
            case STORED_UNITS_AND_SETS:
                printStoredWorkoutUnits();
                printStoredExerciseSets();
                break;
            case LAST_STORED_UNIT_AND_SETS:
                printLastStoredWorkoutUnit();
                break;
            case OBSERVED_AND_STORED_UNITS_AND_SETS:
                printObservedWorkoutUnit(true);
                printStoredWorkoutUnits();
                printStoredExerciseSets();
                break;
            case CURRENT_EXERCISE_INFO:
                printCurrentExerciseInfo();
                break;
            case OBSERVED_UNIT:
                printObservedWorkoutUnit(false);
                break;
            case STORED_UNITS:
                printStoredWorkoutUnits();
                break;
            case OBSERVED_AND_STORED_UNITS:
                printObservedWorkoutUnit(false);
                printStoredWorkoutUnits();
                break;
        }
    }

    public void removeAllWorkoutUnits()
    {
        DataRepository.executeOnceForLiveData(repository.getAllWorkoutUnits(), workoutUnits ->
        {
            if (workoutUnits != null && workoutUnits.size() > 1)
            {
                repository.setCurrentWorkout(workoutUnits.remove(0));
                repository.deleteWorkoutUnits(workoutUnits);
            }
        });
    }
}