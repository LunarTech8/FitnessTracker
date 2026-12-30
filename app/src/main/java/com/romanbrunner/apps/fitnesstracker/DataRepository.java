package com.romanbrunner.apps.fitnesstracker;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.romanbrunner.apps.fitnesstracker.database.AppDatabase;
import com.romanbrunner.apps.fitnesstracker.database.DatabaseJson;
import com.romanbrunner.apps.fitnesstracker.database.DatabaseTransfer;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseInfoDao;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseInfoEntity;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseSetEntity;
import com.romanbrunner.apps.fitnesstracker.database.WorkoutUnitEntity;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;


/* Repository handling the work with exercises. */
public class DataRepository
{
    // --------------------
    // Data code
    // --------------------

    private static final long ROW_ID_NOT_INSERTED = -1L;


    // --------------------
    // Functional code
    // --------------------

    private static DataRepository instance;

    private final AppDatabase database;
    private final MutableLiveData<WorkoutUnitEntity> observableWorkoutUnit;
    private final Executor executor;

    public interface CallbackAction<T>
    {
        void execute(@Nullable T object);
    }

    public interface CallbackCondition<T>
    {
        boolean check(@Nullable T object);
    }

    private DataRepository(final AppDatabase database)
    {
        this.database = database;
        observableWorkoutUnit = new MutableLiveData<>();
        executor = Executors.newSingleThreadExecutor();
        loadCurrentWorkoutUnit();
    }

    private void loadCurrentWorkoutUnit()
    {
        // Load newest workout unit and post its value into its observable as soon as the database is ready:
        executeOnceForLiveData(getNewestWorkoutUnit(), oldWorkoutUnit -> database.getDatabaseCreated().getValue() != null, oldWorkoutUnit ->
        {
            assert oldWorkoutUnit != null : "object cannot be null";
            // Create new entries by cloning last entries:
            final List<ExerciseSetEntity> newExercises = new ArrayList<>();
            DataRepository.executeOnceForLiveData(getExerciseSets(oldWorkoutUnit), oldExerciseSets ->
            {
                assert oldExerciseSets != null : "object cannot be null";
                final Date newWorkoutDate = new Date();  // Set to current date
                final WorkoutUnitEntity newWorkoutUnit = new WorkoutUnitEntity(oldWorkoutUnit, newWorkoutDate);
                for (ExerciseSetEntity exercise : oldExerciseSets)
                {
                    newExercises.add(new ExerciseSetEntity(exercise, newWorkoutUnit.getId()));
                }
                replaceCurrentWorkoutUnit(oldWorkoutUnit, newWorkoutUnit, newExercises);
            });
        });
    }

    private void replaceCurrentWorkoutUnit(final WorkoutUnitEntity currentWorkoutUnit, final WorkoutUnitEntity newWorkoutUnit, final List<ExerciseSetEntity> newExercises)
    {
        // Safeguard against empty new entries:
        if (newWorkoutUnit == null || newExercises == null || newExercises.isEmpty())
        {
            Log.e("replaceCurrentWorkoutUnit", "Replacement aborted because one of the given new entries is null/empty");
            return;
        }
        // Update current entries or replace them by new entries:
        executor.execute(() ->
        {
            database.runInTransaction(() ->
            {
                if (currentWorkoutUnit.getDate() == null)
                {
                    newWorkoutUnit.setId(database.workoutUnitDao().insert(newWorkoutUnit));
                }
                else
                {
                    newWorkoutUnit.setId(currentWorkoutUnit.getId());
                    database.workoutUnitDao().update(newWorkoutUnit);
                    database.exerciseSetDao().deleteByWorkoutUnitId(currentWorkoutUnit.getId());
                }
                for (ExerciseSetEntity exercise : newExercises)
                {
                    exercise.setWorkoutUnitId(newWorkoutUnit.getId());
                }
                database.exerciseSetDao().insert(newExercises);
            });
            /* Update the observable after database operations complete to prevent race conditions where UI tries to load exercise sets before they're properly stored. */
            observableWorkoutUnit.postValue(newWorkoutUnit);
        });
    }

    static DataRepository getInstance(final AppDatabase database)
    {
        if (instance == null)
        {
            synchronized (DataRepository.class)
            {
                if (instance == null)
                {
                    instance = new DataRepository(database);
                }
            }
        }
        return instance;
    }

    public static <T> void executeOnceForLiveData(LiveData<T> liveData, CallbackCondition<T> condition, CallbackAction<T> action)
    {
        liveData.observeForever(new Observer<T>()
        {
            @Override
            /* Is called once directly after observer is added if liveData is not empty. */
            public void onChanged(@Nullable T object)
            {
                if (condition.check(object))
                {
                    action.execute(object);
                    liveData.removeObserver(this);
                }
            }
        });
    }
    public static <T> void executeOnceForLiveData(LiveData<T> liveData, CallbackAction<T> action)
    {
        liveData.observeForever(new Observer<T>()
        {
            @Override
            /* Is called once directly after observer is added if liveData is not empty. */
            public void onChanged(@Nullable T object)
            {
                action.execute(object);
                liveData.removeObserver(this);
            }
        });
    }

    public LiveData<List<ExerciseInfoEntity>> getExerciseInfo(Set<String> names)
    {
        return database.exerciseInfoDao().loadByNames(names);
    }

    public LiveData<List<ExerciseInfoEntity>> getAllExerciseInfo()
    {
        return database.exerciseInfoDao().loadAll();
    }

    public LiveData<List<ExerciseSetEntity>> getTemplateExerciseSets(String exerciseInfoName)
    {
        return database.exerciseSetDao().loadTemplateByExerciseInfoName(exerciseInfoName);
    }

    public LiveData<WorkoutUnitEntity> getCurrentWorkoutUnit()
    {
        return observableWorkoutUnit;
    }

    public LiveData<WorkoutUnitEntity> getNewestWorkoutUnit()
    {
        return database.workoutUnitDao().loadNewest();
    }
    public LiveData<WorkoutUnitEntity> getNewestWorkoutUnit(String studio)
    {
        return database.workoutUnitDao().loadNewestByStudio(studio);
    }
    public LiveData<WorkoutUnitEntity> getNewestWorkoutUnit(String studio, String name)
    {
        return database.workoutUnitDao().loadNewestByStudioAndName(studio, name);
    }

    public LiveData<WorkoutUnitEntity> getLastWorkoutUnit()
    {
        return database.workoutUnitDao().loadLast();
    }

    public LiveData<List<WorkoutUnitEntity>> getAllWorkoutUnits()
    {
        return database.workoutUnitDao().loadAll();
    }

    public LiveData<List<WorkoutUnitEntity>> getAllDatedWorkoutUnits()
    {
        return database.workoutUnitDao().loadAllDated();
    }

    public LiveData<List<WorkoutUnitEntity>> getAllWorkoutUnits(String studio)
    {
        return database.workoutUnitDao().loadAllByStudio(studio);
    }
    public LiveData<List<WorkoutUnitEntity>> getAllWorkoutUnits(String studio, String name)
    {
        return database.workoutUnitDao().loadAllByStudioAndName(studio, name);
    }

    public LiveData<List<ExerciseSetEntity>> getExerciseSets(WorkoutUnitEntity workoutUnit)
    {
        return database.exerciseSetDao().loadByWorkoutUnitId(workoutUnit.getId());
    }

    public LiveData<List<ExerciseSetEntity>> getAllExerciseSets()
    {
        return database.exerciseSetDao().loadAll();
    }

    public void storeExerciseInfo(final List<ExerciseInfoEntity> exerciseInfoList)
    {
        // Insert or update given entries (skip unchanged default exercises):
        executor.execute(() ->
        {
            ExerciseInfoDao exerciseInfoDao = database.exerciseInfoDao();
            for (ExerciseInfoEntity exerciseInfo: exerciseInfoList)
            {
                if (exerciseInfo.getName().startsWith(ExerciseInfoEntity.NEW_EXERCISE_NAME_PREFIX))
                {
                    continue;
                }
                if (exerciseInfoDao.insertIgnore(exerciseInfo) == ROW_ID_NOT_INSERTED)
                {
                    exerciseInfoDao.update(exerciseInfo);
                }
            }
        });
    }

    public void removeExerciseCompletely(String exerciseInfoName)
    {
        executor.execute(() -> database.runInTransaction(() ->
        {
            // Delete all exercise sets referencing this exercise:
            database.exerciseSetDao().deleteByExerciseInfoName(exerciseInfoName);
            // Update all workout units to remove this exercise from their exerciseNames:
            List<WorkoutUnitEntity> allWorkoutUnits = database.workoutUnitDao().loadAllSync();
            for (WorkoutUnitEntity workoutUnit : allWorkoutUnits)
            {
                String names = workoutUnit.getExerciseNames();
                if (names != null && WorkoutUnitEntity.exerciseNames2NameSet(names).contains(exerciseInfoName))
                {
                    String updatedNames = WorkoutUnitEntity.removeExerciseFromNames(names, exerciseInfoName);
                    if (updatedNames.isEmpty())
                    {
                        database.workoutUnitDao().delete(workoutUnit);
                    }
                    else
                    {
                        workoutUnit.setExerciseNames(updatedNames);
                        database.workoutUnitDao().update(workoutUnit);
                    }
                }
            }
            // Delete the exercise info entry:
            database.exerciseInfoDao().deleteByName(exerciseInfoName);
        }));
    }

    public CompletableFuture<DatabaseJson.Content> loadDatabaseContent()
    {
        return CompletableFuture.supplyAsync(() -> database.runInTransaction(() -> DatabaseJson.loadContent(database)), executor);
    }

    public CompletableFuture<Void> importDatabase(@NonNull DatabaseTransfer transfer)
    {
        return CompletableFuture.runAsync(() -> database.runInTransaction(() ->
        {
            transfer.importInto(database);
            return null;
        }), executor);
    }

    /* Has to be called on the main thread. */
    public void reloadCurrentWorkoutUnit()
    {
        observableWorkoutUnit.setValue(null);  // Observers must drop the old workout unit before the new one is loaded
        loadCurrentWorkoutUnit();
    }

    public void setCurrentWorkout(WorkoutUnitEntity workoutUnit)
    {
        observableWorkoutUnit.setValue(workoutUnit);
    }

    public void storeWorkout(@NonNull WorkoutUnitEntity workoutUnit, @NonNull List<ExerciseSetEntity> exerciseSets)
    {
        executor.execute(() ->
        {
            database.runInTransaction(() ->
            {
                database.workoutUnitDao().update(workoutUnit);
                database.exerciseSetDao().deleteByWorkoutUnitId(workoutUnit.getId());
                for (ExerciseSetEntity exerciseSet : exerciseSets)
                {
                    exerciseSet.setWorkoutUnitId(workoutUnit.getId());
                }
                database.exerciseSetDao().insert(exerciseSets);
                storeWorkoutTemplate(workoutUnit, exerciseSets);
            });
        });
    }

    public void deleteWorkoutUnits(List<WorkoutUnitEntity> workoutUnits)
    {
        executor.execute(() -> database.workoutUnitDao().delete(workoutUnits));
    }

    public void finishWorkout(@NonNull WorkoutUnitEntity oldWorkoutUnit, @NonNull List<ExerciseSetEntity> oldExerciseSets)
    {
        // Update current entries:
        executor.execute(() ->
        {
            database.runInTransaction(() ->
            {
                database.workoutUnitDao().update(oldWorkoutUnit);
                database.exerciseSetDao().deleteByWorkoutUnitId(oldWorkoutUnit.getId());
                for (ExerciseSetEntity exerciseSet : oldExerciseSets)
                {
                    exerciseSet.setWorkoutUnitId(oldWorkoutUnit.getId());
                }
                database.exerciseSetDao().insert(oldExerciseSets);
                storeWorkoutTemplate(oldWorkoutUnit, oldExerciseSets);
                // Replace template exercise sets for each non-default exercise:
                var groupedSets = oldExerciseSets.stream()
                    .filter(set -> !set.getExerciseInfoName().startsWith(ExerciseInfoEntity.NEW_EXERCISE_NAME_PREFIX))
                    .collect(Collectors.groupingBy(ExerciseSetEntity::getExerciseInfoName));
                for (var entry : groupedSets.entrySet())
                {
                    List<ExerciseSetEntity> templates = new ArrayList<>();
                    for (ExerciseSetEntity set : entry.getValue())
                    {
                        templates.add(new ExerciseSetEntity(null, entry.getKey(), set.getRepeats(), set.getWeight(), set.getSide()));
                    }
                    database.exerciseSetDao().replaceTemplateByExerciseInfoName(entry.getKey(), templates);
                }
            });
        });
        // Clone new entries:
        final WorkoutUnitEntity newWorkoutUnit = new WorkoutUnitEntity(oldWorkoutUnit);
        final List<ExerciseSetEntity> newExercises = new ArrayList<>(oldExerciseSets.size());
        // Insert new entries:
        executor.execute(() ->
        {
            database.runInTransaction(() ->
            {
                newWorkoutUnit.setId(database.workoutUnitDao().insert(newWorkoutUnit));
                for (ExerciseSetEntity exercise : oldExerciseSets)
                {
                    newExercises.add(new ExerciseSetEntity(exercise, newWorkoutUnit.getId()));
                }
                database.exerciseSetDao().insert(newExercises);
            });
            observableWorkoutUnit.postValue(newWorkoutUnit);
        });
    }

    public void changeWorkout(@NonNull WorkoutUnitEntity baseWorkoutUnit)
    {
        DataRepository.executeOnceForLiveData(observableWorkoutUnit, currentWorkoutUnit ->
        {
            assert currentWorkoutUnit != null : "object cannot be null";
            final Date workoutDate = currentWorkoutUnit.getDate();
            final WorkoutUnitEntity newWorkoutUnit = new WorkoutUnitEntity(baseWorkoutUnit, workoutDate);
            /* Ensure we're getting exercise sets from the newest workout unit. */
            /* The baseWorkoutUnit should already be the newest, but we explicitly get its exercise sets using its original ID to ensure we get the most recent saved state. */
            DataRepository.executeOnceForLiveData(getExerciseSets(baseWorkoutUnit), oldExerciseSets ->
            {
                assert oldExerciseSets != null : "object cannot be null";
                // Create new exercises for the current session by cloning from the base workout:
                final List<ExerciseSetEntity> newExercises = new ArrayList<>();
                for (ExerciseSetEntity exercise : oldExerciseSets)
                {
                    newExercises.add(new ExerciseSetEntity(exercise, newWorkoutUnit.getId()));
                }
                // Replace the current workout data with the new workout configuration:
                replaceCurrentWorkoutUnit(currentWorkoutUnit, newWorkoutUnit, newExercises);
            });
        });
    }

    private void storeWorkoutTemplate(WorkoutUnitEntity workoutUnit, List<ExerciseSetEntity> exerciseSets)
    {
        final var workoutUnitDao = database.workoutUnitDao();
        // Find the reusable template for this studio and workout:
        WorkoutUnitEntity template = workoutUnitDao.loadTemplateSync(workoutUnit.getStudio(), workoutUnit.getName());
        if (template == null)
        {
            template = new WorkoutUnitEntity(workoutUnit, null);
            template.setId(workoutUnitDao.insert(template));
        }
        else
        {
            // Refresh its metadata and clear the previous set rows:
            template.setDescription(workoutUnit.getDescription());
            template.setExerciseNames(workoutUnit.getExerciseNames());
            workoutUnitDao.update(template);
            database.exerciseSetDao().deleteByWorkoutUnitId(template.getId());
        }
        // Copy the supplied sets as unfinished reusable template rows:
        final List<ExerciseSetEntity> templateExerciseSets = new ArrayList<>(exerciseSets.size());
        for (ExerciseSetEntity exerciseSet : exerciseSets)
        {
            templateExerciseSets.add(new ExerciseSetEntity(exerciseSet, template.getId()));
        }
        if (!templateExerciseSets.isEmpty())
        {
            database.exerciseSetDao().insert(templateExerciseSets);
        }
    }
}