package com.romanbrunner.apps.fitnesstracker.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.res.ResourcesCompat;
import androidx.databinding.DataBindingUtil;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.romanbrunner.apps.fitnesstracker.DataRepository;
import com.romanbrunner.apps.fitnesstracker.R;
import com.romanbrunner.apps.fitnesstracker.database.DatabaseTransfer;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseInfoEntity;
import com.romanbrunner.apps.fitnesstracker.database.ExerciseSetEntity;
import com.romanbrunner.apps.fitnesstracker.database.WorkoutUnitEntity;
import com.romanbrunner.apps.fitnesstracker.databinding.WorkoutScreenBinding;
import com.romanbrunner.apps.fitnesstracker.model.ExerciseSide;
import com.romanbrunner.apps.fitnesstracker.viewmodels.MainViewModel;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;


public class MainActivity extends AppCompatActivity
{
    // --------------------
    // Data code
    // --------------------

    public final static boolean DEBUG_MODE_ACTIVE = true;
    private final static String PREFS_NAME = "GlobalPreferences";
    private final static String PREFS_KEY_THEME_ID = "currentThemeId";
    private final static String PREFS_KEY_WEIGHT_UNIT_LBS = "isWeightUnitLbs";
    private final static String PICTURE_MIME_TYPE = "image/*";
    private final static String PICTURE_FILE_EXTENSION = ".jpg";
    private final static String DATABASE_EXPORT_MIME_TYPE = "application/zip";
    private final static String DATABASE_IMPORT_MIME_TYPE = "*/*";  // Not all file providers report the zip type
    private final static String DATABASE_FILE_NAME_PREFIX = "fitness-tracker-";
    private final static String DATABASE_FILE_EXTENSION = ".zip";
    private final static Uri DOWNLOAD_FOLDER_URI = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:" + Environment.DIRECTORY_DOWNLOADS);
    private final static long LONG_PRESS_DURATION_MS = 5000;
    private final static int PICTURE_MAX_WIDTH = 1080;
    private final static int PICTURE_JPEG_QUALITY = 90;
    private final static int THEME_ID_SYSTEM = 0;
    private final static int THEME_ID_LIGHT = 1;
    private final static int THEME_ID_DARK = 2;
    private final static float NEW_EXERCISE_WEIGHT = 0F;


    // --------------------
    // Functional code
    // --------------------

    private ExerciseInfoAdapter adapter;
    private ArrayAdapter<String> studioSpinnerAdapter;
    private ArrayAdapter<String> workoutSpinnerAdapter;
    private ActivityResultLauncher<String> pictureLauncher;
    private ActivityResultLauncher<String> databaseExportLauncher;
    private ActivityResultLauncher<String[]> databaseImportLauncher;
    private ExerciseInfoEntity pictureTargetExerciseInfo;
    private WorkoutScreenBinding binding;
    private MainViewModel viewModel;
    private int nextUnfinishedAbovePosition = RecyclerView.NO_POSITION;
    private int nextUnfinishedBelowPosition = RecyclerView.NO_POSITION;

    private static int currentThemeId = THEME_ID_SYSTEM;
    public static boolean isEditModeActive = false;
    public static boolean isWeightUnitLbs = false;  // Weights are always stored in kg, only their display is converted
    public static MainViewModel.DebugLogMode debugLogMode = MainViewModel.DebugLogMode.OBSERVED_AND_STORED_UNITS;

    private static int determineNamePostfixCounter(List<ExerciseInfoEntity> exerciseInfoList, String exerciseName)
    {
        final var existingNames = exerciseInfoList.stream().map(ExerciseInfoEntity::getName).collect(Collectors.toSet());
        int namePostfixCounter = 1;
        while (existingNames.contains(exerciseName + namePostfixCounter))
        {
            namePostfixCounter++;
        }
        return namePostfixCounter;
    }

    private void finishWorkout()
    {
        final List<ExerciseInfoEntity> exerciseInfo = adapter.getExerciseInfo();
        final List<ExerciseSetEntity> orderedExerciseSets = adapter.getExerciseSets();
        viewModel.storeExerciseInfo(exerciseInfo);
        viewModel.finishWorkout((WorkoutUnitEntity)binding.getWorkoutUnit(), orderedExerciseSets);
    }

    private void storeExerciseInfo(ExerciseInfoEntity exerciseInfo)
    {
        viewModel.storeExerciseInfo(Collections.singletonList(exerciseInfo));
    }

    private void showRemoveExerciseDialog(String exerciseInfoName)
    {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.t_removeExerciseDialogTitle);
        builder.setMessage(getString(R.string.t_removeExerciseDialogMessage, exerciseInfoName));
        builder.setIcon(android.R.drawable.ic_dialog_alert);
        builder.setPositiveButton(android.R.string.yes, (dialog, whichButton) -> viewModel.removeExerciseCompletely(exerciseInfoName));
        builder.setNegativeButton(android.R.string.no, null);
        builder.show();
    }

    private void showRemovePictureDialog(ExerciseInfoEntity exerciseInfo, String pictureName)
    {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.t_removePictureDialogTitle);
        builder.setMessage(R.string.t_removePictureDialogMessage);
        builder.setIcon(android.R.drawable.ic_dialog_alert);
        builder.setPositiveButton(android.R.string.yes, (DialogInterface dialog, int whichButton) ->
        {
            adapter.removePicture(exerciseInfo, pictureName);
            viewModel.storeExerciseInfo(Collections.singletonList(exerciseInfo));
            //noinspection ResultOfMethodCallIgnored
            ExerciseInfoEntity.pictureName2File(getFilesDir(), pictureName).delete();  // Bundled asset pictures have no file and are only unlinked
        });
        builder.setNegativeButton(android.R.string.no, null);
        builder.show();
    }

    private void hideKeyboard(View view)
    {
        InputMethodManager inputMethodManager =(InputMethodManager)getSystemService(Activity.INPUT_METHOD_SERVICE);
        Objects.requireNonNull(inputMethodManager).hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    private void pickPicture(ExerciseInfoEntity exerciseInfo)
    {
        pictureTargetExerciseInfo = exerciseInfo;
        pictureLauncher.launch(PICTURE_MIME_TYPE);
    }

    /* Stores a downscaled copy of the picked picture in the app files directory and returns its file name (null on failure). */
    private @Nullable String importPicture(@NonNull Uri pictureUri)
    {
        final String logTag = "importPicture";
        final String pictureName = UUID.randomUUID() + PICTURE_FILE_EXTENSION;
        final File pictureFile = ExerciseInfoEntity.pictureName2File(getFilesDir(), pictureName);
        try
        {
            final Bitmap picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), pictureUri), (ImageDecoder decoder, ImageDecoder.ImageInfo info, ImageDecoder.Source source) -> { decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); decoder.setTargetSampleSize(Math.max(1, info.getSize().getWidth() / PICTURE_MAX_WIDTH)); });
            //noinspection ResultOfMethodCallIgnored
            Objects.requireNonNull(pictureFile.getParentFile()).mkdirs();
            try (var output = new FileOutputStream(pictureFile))
            {
                picture.compress(Bitmap.CompressFormat.JPEG, PICTURE_JPEG_QUALITY, output);
            }
            return pictureName;
        }
        catch (IOException exception)
        {
            Log.e(logTag, "Could not import exercise picture " + pictureUri, exception);
            return null;
        }
    }

    private void addPickedPicture(@Nullable Uri pictureUri)
    {
        final ExerciseInfoEntity targetExerciseInfo = pictureTargetExerciseInfo;
        pictureTargetExerciseInfo = null;
        if (pictureUri == null || targetExerciseInfo == null) { return; }  // Picker was cancelled or activity was recreated meanwhile
        CompletableFuture.supplyAsync(() -> importPicture(pictureUri)).thenAcceptAsync((String pictureName) ->
        {
            if (pictureName == null) { return; }
            adapter.addPicture(targetExerciseInfo, pictureName);
            viewModel.storeExerciseInfo(Collections.singletonList(targetExerciseInfo));  // Stored directly to never lose the link to the imported file
        }, getMainExecutor());
    }

    private void exportDatabase(@Nullable Uri targetUri)
    {
        if (targetUri == null) { return; }  // Picker was cancelled
        startTransfer(new DatabaseTransfer(this, targetUri, true));
    }

    private void importDatabase(@NonNull Uri sourceUri)
    {
        binding.setIsWorkoutLoading(true);  // Prevents changes to the old workout during the import
        startTransfer(new DatabaseTransfer(this, sourceUri, false));
    }

    private void startTransfer(@NonNull DatabaseTransfer transfer)
    {
        viewModel.prepareTransfer(transfer).whenCompleteAsync((Void result, Throwable exception) ->
        {
            if (exception != null) { failTransfer(transfer, exception); }
            else if (transfer.getMissingPictureCount() == 0) { finishTransfer(transfer); }
            else { showMissingPicturesDialog(transfer); }
        }, getMainExecutor());
    }

    private void showMissingPicturesDialog(@NonNull DatabaseTransfer transfer)
    {
        if (isFinishing() || isDestroyed())
        {
            abortTransfer(transfer);
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(transfer.isExport() ? R.string.t_exportDatabaseButton : R.string.t_importDatabaseButton);
        builder.setMessage(getString(transfer.isExport() ? R.string.t_exportMissingPicturesDialogMessage : R.string.t_importMissingPicturesDialogMessage, transfer.getMissingPictureCount(), transfer.getPictureCount()));
        builder.setIcon(android.R.drawable.ic_dialog_alert);
        builder.setCancelable(false);
        builder.setPositiveButton(R.string.t_transferContinueButton, (DialogInterface dialog, int whichButton) -> finishTransfer(transfer));
        builder.setNegativeButton(R.string.t_transferAbortButton, (DialogInterface dialog, int whichButton) -> abortTransfer(transfer));
        builder.show();
    }

    private void finishTransfer(@NonNull DatabaseTransfer transfer)
    {
        viewModel.finishTransfer(transfer).whenCompleteAsync((Void result, Throwable exception) ->
        {
            if (exception != null) { failTransfer(transfer, exception); }
            else { Toast.makeText(getApplicationContext(), transfer.isExport() ? R.string.t_databaseExportFinished : R.string.t_databaseImportFinished, Toast.LENGTH_LONG).show(); }
        }, getMainExecutor());
    }

    private void failTransfer(@NonNull DatabaseTransfer transfer, @NonNull Throwable exception)
    {
        Log.e("failTransfer", "Database transfer failed", exception);
        abortTransfer(transfer);
        Toast.makeText(getApplicationContext(), transfer.isExport() ? R.string.e_databaseExportFailed : R.string.e_databaseImportFailed, Toast.LENGTH_LONG).show();
    }

    private void abortTransfer(@NonNull DatabaseTransfer transfer)
    {
        viewModel.discardTransfer(transfer);
        binding.setIsWorkoutLoading(binding.getWorkoutUnit() == null);
    }

    private void showImportDatabaseDialog(@Nullable Uri sourceUri)
    {
        if (sourceUri == null) { return; }  // Picker was cancelled
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.t_importDatabaseButton);
        builder.setMessage(R.string.t_importDatabaseDialogMessage);
        builder.setIcon(android.R.drawable.ic_dialog_alert);
        builder.setPositiveButton(android.R.string.yes, (DialogInterface dialog, int whichButton) -> importDatabase(sourceUri));
        builder.setNegativeButton(android.R.string.no, null);
        builder.show();
    }

    private void updateFinishedExercises()
    {
        final var exercisesDone = adapter.getExerciseSets().stream().collect(Collectors.groupingBy(ExerciseSetEntity::getExerciseInfoName)).values().stream().filter(sets -> sets.stream().allMatch(ExerciseSetEntity::isDone)).count();
        final var exercisesTotal = adapter.getExerciseSets().stream().map(ExerciseSetEntity::getExerciseInfoName).distinct().count();
        if (exercisesDone > exercisesTotal)
        {
            Log.e("updateFinishedExercises", "Counter for finished exercises is invalid (" + exercisesDone + "/" + exercisesTotal + ")");
        }
        binding.setFinishedExercises(getString(R.string.t_finishedExercisesText, exercisesDone, exercisesTotal));
        binding.finishButton.getBackground().clearColorFilter();
        if (exercisesDone == exercisesTotal)
        {
            binding.finishButton.getBackground().setColorFilter(ResourcesCompat.getColor(getResources(), R.color.colorAccent, null), PorterDuff.Mode.MULTIPLY);
        }
        adapter.refreshDoneStates();
        binding.exercisesBoard.post(this::updateUnfinishedIndicators);
    }

    private void updateUnfinishedIndicators()
    {
        final var layoutManager = (LinearLayoutManager)binding.exercisesBoard.getLayoutManager();
        if (layoutManager == null || adapter.getItemCount() == 0)
        {
            binding.unfinishedAboveIndicator.setText(String.valueOf(0));
            binding.unfinishedBelowIndicator.setText(String.valueOf(0));
            binding.unfinishedAboveIndicator.getBackground().setColorFilter(ResourcesCompat.getColor(getResources(), R.color.colorAccent, null), PorterDuff.Mode.MULTIPLY);
            binding.unfinishedBelowIndicator.getBackground().setColorFilter(ResourcesCompat.getColor(getResources(), R.color.colorAccent, null), PorterDuff.Mode.MULTIPLY);
            binding.nextUnfinishedAbovePreview.getRoot().setVisibility(View.GONE);
            binding.nextUnfinishedBelowPreview.getRoot().setVisibility(View.GONE);
            return;
        }
        int firstVisiblePosition = layoutManager.findFirstVisibleItemPosition();
        int lastVisiblePosition = layoutManager.findLastVisibleItemPosition();
        if (firstVisiblePosition == RecyclerView.NO_POSITION)
        {
            firstVisiblePosition = 0;
            lastVisiblePosition = adapter.getItemCount() - 1;
        }
        int unfinishedAbove = 0;
        for (int i = 0; i < firstVisiblePosition; i++)
        {
            if (!adapter.isExerciseFinishedAtPosition(i)) { unfinishedAbove++; }
        }
        int unfinishedBelow = 0;
        for (int i = lastVisiblePosition + 1; i < adapter.getItemCount(); i++)
        {
            if (!adapter.isExerciseFinishedAtPosition(i)) { unfinishedBelow++; }
        }
        binding.unfinishedAboveIndicator.setText(String.valueOf(unfinishedAbove));
        binding.unfinishedBelowIndicator.setText(String.valueOf(unfinishedBelow));
        binding.unfinishedAboveIndicator.getBackground().clearColorFilter();
        binding.unfinishedBelowIndicator.getBackground().clearColorFilter();
        if (unfinishedAbove == 0)
        {
            binding.unfinishedAboveIndicator.getBackground().setColorFilter(ResourcesCompat.getColor(getResources(), R.color.colorAccent, null), PorterDuff.Mode.MULTIPLY);
        }
        if (unfinishedBelow == 0)
        {
            binding.unfinishedBelowIndicator.getBackground().setColorFilter(ResourcesCompat.getColor(getResources(), R.color.colorAccent, null), PorterDuff.Mode.MULTIPLY);
        }
        updateExercisePreviews(firstVisiblePosition, lastVisiblePosition);
    }

    private void updateExercisePreviews(int firstVisiblePosition, int lastVisiblePosition)
    {
        // Hide the next unfinished exercise previews in edit mode:
        if (isEditModeActive)
        {
            nextUnfinishedAbovePosition = RecyclerView.NO_POSITION;
            nextUnfinishedBelowPosition = RecyclerView.NO_POSITION;
            binding.nextUnfinishedAbovePreview.getRoot().setVisibility(View.GONE);
            binding.nextUnfinishedBelowPreview.getRoot().setVisibility(View.GONE);
            return;
        }
        // Find next unfinished exercise above visible area:
        nextUnfinishedAbovePosition = RecyclerView.NO_POSITION;
        for (int i = firstVisiblePosition - 1; i >= 0; i--)
        {
            if (!adapter.isExerciseFinishedAtPosition(i))
            {
                nextUnfinishedAbovePosition = i;
                break;
            }
        }
        // Find next unfinished exercise below visible area:
        nextUnfinishedBelowPosition = RecyclerView.NO_POSITION;
        for (int i = lastVisiblePosition + 1; i < adapter.getItemCount(); i++)
        {
            if (!adapter.isExerciseFinishedAtPosition(i))
            {
                nextUnfinishedBelowPosition = i;
                break;
            }
        }
        // Update above preview:
        if (nextUnfinishedAbovePosition != RecyclerView.NO_POSITION)
        {
            final var info = adapter.getExerciseInfoAtPosition(nextUnfinishedAbovePosition);
            binding.nextUnfinishedAbovePreview.setExerciseInfo(info);
            binding.nextUnfinishedAbovePreview.setIsHidden(true);
            binding.nextUnfinishedAbovePreview.setIsDone(false);
            binding.nextUnfinishedAbovePreview.setIsEditModeActive(false);
            binding.nextUnfinishedAbovePreview.exerciseNameField.setFocusable(false);
            binding.nextUnfinishedAbovePreview.exerciseNameField.setFocusableInTouchMode(false);
            binding.nextUnfinishedAbovePreview.exerciseNameField.setCursorVisible(false);
            binding.nextUnfinishedAbovePreview.exerciseNameField.setLongClickable(false);
            binding.nextUnfinishedAbovePreview.exerciseTokenField.setFocusable(false);
            binding.nextUnfinishedAbovePreview.exerciseTokenField.setFocusableInTouchMode(false);
            binding.nextUnfinishedAbovePreview.exerciseTokenField.setCursorVisible(false);
            binding.nextUnfinishedAbovePreview.exerciseTokenField.setLongClickable(false);
            binding.nextUnfinishedAbovePreview.executePendingBindings();
            binding.nextUnfinishedAbovePreview.getRoot().setVisibility(View.VISIBLE);
        }
        else
        {
            binding.nextUnfinishedAbovePreview.getRoot().setVisibility(View.GONE);
        }
        // Update below preview:
        if (nextUnfinishedBelowPosition != RecyclerView.NO_POSITION)
        {
            final var info = adapter.getExerciseInfoAtPosition(nextUnfinishedBelowPosition);
            binding.nextUnfinishedBelowPreview.setExerciseInfo(info);
            binding.nextUnfinishedBelowPreview.setIsHidden(true);
            binding.nextUnfinishedBelowPreview.setIsDone(false);
            binding.nextUnfinishedBelowPreview.setIsEditModeActive(false);
            binding.nextUnfinishedBelowPreview.exerciseNameField.setFocusable(false);
            binding.nextUnfinishedBelowPreview.exerciseNameField.setFocusableInTouchMode(false);
            binding.nextUnfinishedBelowPreview.exerciseNameField.setCursorVisible(false);
            binding.nextUnfinishedBelowPreview.exerciseNameField.setLongClickable(false);
            binding.nextUnfinishedBelowPreview.exerciseTokenField.setFocusable(false);
            binding.nextUnfinishedBelowPreview.exerciseTokenField.setFocusableInTouchMode(false);
            binding.nextUnfinishedBelowPreview.exerciseTokenField.setCursorVisible(false);
            binding.nextUnfinishedBelowPreview.exerciseTokenField.setLongClickable(false);
            binding.nextUnfinishedBelowPreview.executePendingBindings();
            binding.nextUnfinishedBelowPreview.getRoot().setVisibility(View.VISIBLE);
        }
        else
        {
            binding.nextUnfinishedBelowPreview.getRoot().setVisibility(View.GONE);
        }
    }

    private void scrollToExercise(int position)
    {
        if (position != RecyclerView.NO_POSITION) { binding.exercisesBoard.smoothScrollToPosition(position); }
    }

    private void scrollToOutermostUnfinishedExercise(boolean scrollUp)
    {
        if (adapter.getItemCount() == 0) { return; }
        if (scrollUp)
        {
            for (int i = 0; i < adapter.getItemCount(); i++)
            {
                if (!adapter.isExerciseFinishedAtPosition(i))
                {
                    binding.exercisesBoard.smoothScrollToPosition(i);
                    return;
                }
            }
        }
        else
        {
            for (int i = adapter.getItemCount() - 1; i >= 0; i--)
            {
                if (!adapter.isExerciseFinishedAtPosition(i))
                {
                    binding.exercisesBoard.smoothScrollToPosition(i);
                    return;
                }
            }
        }
    }

    private void updateEditMode()
    {
        binding.setIsEditModeActive(isEditModeActive);
        binding.studioText.setFocusable(isEditModeActive);
        binding.studioText.setEnabled(isEditModeActive);
        binding.studioText.setFocusableInTouchMode(isEditModeActive);
        binding.workoutText.setFocusable(isEditModeActive);
        binding.workoutText.setEnabled(isEditModeActive);
        binding.workoutText.setFocusableInTouchMode(isEditModeActive);
        adapter.notifyDataSetChanged();
        binding.executePendingBindings();
    }

    private void addNewExercise()
    {
        String newExerciseName = ExerciseInfoEntity.NEW_EXERCISE_NAME_PREFIX;
        final List<ExerciseInfoEntity> newExerciseInfoList = adapter.getExerciseInfo();
        newExerciseName += determineNamePostfixCounter(newExerciseInfoList, newExerciseName);
        ExerciseInfoEntity newExerciseInfo = new ExerciseInfoEntity(newExerciseName);
        newExerciseInfoList.add(newExerciseInfo);
        viewModel.storeExerciseInfo(Collections.singletonList(newExerciseInfo));
        final List<ExerciseSetEntity> newExerciseSetsList = adapter.getExerciseSets();
        newExerciseSetsList.add(new ExerciseSetEntity(Objects.requireNonNull(viewModel.getCurrentWorkoutUnit().getValue()).getId(), newExerciseName, ExerciseSetAdapter.WEIGHTED_EXERCISE_REPEATS_MIN, NEW_EXERCISE_WEIGHT, ExerciseSide.BOTH));
        // Add new exercise to workout unit and exercise adapter:
        final WorkoutUnitEntity workoutUnit = (WorkoutUnitEntity)binding.getWorkoutUnit();
        workoutUnit.setExerciseNames(WorkoutUnitEntity.exerciseSets2exerciseNames(newExerciseSetsList));
        adapter.setExercise(workoutUnit.getExerciseNames(), newExerciseInfoList, newExerciseSetsList);
        binding.exercisesBoard.smoothScrollToPosition(adapter.getItemCount());
    }

    private void addExistingExercise(String exerciseInfoName)
    {
        // Load exercise info by name:
        DataRepository.executeOnceForLiveData(viewModel.getExerciseInfoByNames(Collections.singleton(exerciseInfoName)), exerciseInfoList ->
        {
            assert exerciseInfoList != null : "object cannot be null";
            // Load template exercise sets:
            DataRepository.executeOnceForLiveData(viewModel.getTemplateExerciseSets(exerciseInfoName), templateSets ->
            {
                assert templateSets != null : "object cannot be null";
                final long currentWorkoutUnitId = Objects.requireNonNull(viewModel.getCurrentWorkoutUnit().getValue()).getId();
                final List<ExerciseInfoEntity> newExerciseInfoList = adapter.getExerciseInfo();
                final List<ExerciseSetEntity> newExerciseSetsList = adapter.getExerciseSets();
                for (ExerciseInfoEntity info : exerciseInfoList)
                {
                    if (Objects.equals(info.getName(), exerciseInfoName))
                    {
                        newExerciseInfoList.add(info);
                        break;
                    }
                }
                // Clone template sets with current workout date (or create default if no templates exist):
                if (templateSets.isEmpty())
                {
                    newExerciseSetsList.add(new ExerciseSetEntity(currentWorkoutUnitId, exerciseInfoName, ExerciseSetAdapter.WEIGHTED_EXERCISE_REPEATS_MIN, NEW_EXERCISE_WEIGHT, ExerciseSide.BOTH));
                }
                else
                {
                    for (ExerciseSetEntity set : templateSets)
                    {
                        newExerciseSetsList.add(new ExerciseSetEntity(currentWorkoutUnitId, exerciseInfoName, set.getRepeats(), set.getWeight(), set.getSide()));
                    }
                }
                // Add exercise to workout unit and exercise adapter:
                final WorkoutUnitEntity workoutUnit = (WorkoutUnitEntity)binding.getWorkoutUnit();
                workoutUnit.setExerciseNames(WorkoutUnitEntity.exerciseSets2exerciseNames(newExerciseSetsList));
                adapter.setExercise(workoutUnit.getExerciseNames(), newExerciseInfoList, newExerciseSetsList);
                binding.exercisesBoard.smoothScrollToPosition(adapter.getItemCount());
            });
        });
    }

    private void updateTheme()
    {
        switch (currentThemeId)
        {
            default:
                currentThemeId = THEME_ID_SYSTEM;
            case THEME_ID_SYSTEM:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
            case THEME_ID_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case THEME_ID_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
        }
    }

    private void setEditTextFocusInTopBox(View view, boolean hasFocus)
    {
        if (!hasFocus)
        {
            // Hide keyboard when tapping out of edit text:
            hideKeyboard(view);
        }
    }

    private void setEditTextFocusInExercisesBoard(View view, boolean hasFocus)
    {
        if (!hasFocus)
        {
            // Hide keyboard when tapping out of edit text:
            hideKeyboard(view);
        }
        else
        {
            // Minimize top box to have enough space for keyboard and edit text:
            binding.setIsTopBoxMinimized(true);
        }
    }

    // Update the layout binding when the data in the view model changes:
    private void subscribeUi()
    {
        // Current workout entry:
        viewModel.getCurrentWorkoutUnit().observe(this, (@Nullable WorkoutUnitEntity workoutUnit) ->
        {
            if (workoutUnit != null)  // workoutUnit will be null at first as long as observableWorkoutUnit isn't loaded from the database yet
            {
                DataRepository.executeOnceForLiveData(viewModel.getExerciseSets(workoutUnit), exerciseSetList -> exerciseSetList != null && !exerciseSetList.isEmpty(), exerciseSetList ->
                {
                    assert exerciseSetList != null : "object cannot be null";
                    DataRepository.executeOnceForLiveData(viewModel.getExerciseInfo(exerciseSetList), exerciseInfoList ->
                    {
                        assert exerciseInfoList != null : "object cannot be null";
                        binding.setWorkoutUnit(workoutUnit);
                        adapter.setExercise(workoutUnit.getExerciseNames(), exerciseInfoList, exerciseSetList);
                        binding.setIsWorkoutLoading(false);
                        binding.executePendingBindings();
                        updateFinishedExercises();
                    });
                });
                DataRepository.executeOnceForLiveData(viewModel.getAllWorkoutUnits(), workoutUnits -> workoutUnits != null && !workoutUnits.isEmpty(), workoutUnits ->
                {
                    assert workoutUnits != null : "object cannot be null";
                    // Get all workout studios and workout names of current studio:
                    var workoutStudios = new LinkedHashSet<String>();
                    var workoutNames = new LinkedHashSet<String>();
                    for (WorkoutUnitEntity workout: workoutUnits)
                    {
                        workoutStudios.add(workout.getStudio());  // Duplicate names will automatically be ignored in a Set
                        if (Objects.equals(workout.getStudio(), workoutUnit.getStudio()))
                        {
                            workoutNames.add(workout.getName());  // Duplicate names will automatically be ignored in a Set
                        }
                    }
                    // Update spinner adapter entries:
                    studioSpinnerAdapter.clear();
                    studioSpinnerAdapter.addAll(new ArrayList<>(workoutStudios));
                    studioSpinnerAdapter.notifyDataSetChanged();
                    workoutSpinnerAdapter.clear();
                    workoutSpinnerAdapter.addAll(new ArrayList<>(workoutNames));
                    workoutSpinnerAdapter.notifyDataSetChanged();
                    // Set correct spinner selections to match current workout:
                    final int studioIndex = studioSpinnerAdapter.getPosition(workoutUnit.getStudio());
                    if (studioIndex >= 0) { binding.studioSpinner.setSelection(studioIndex); }
                    final int workoutIndex = workoutSpinnerAdapter.getPosition(workoutUnit.getName());
                    if (workoutIndex >= 0) { binding.workoutSpinner.setSelection(workoutIndex); }
                });
            }
            else
            {
                binding.setWorkoutUnit(null);
                binding.setIsWorkoutLoading(true);
                binding.executePendingBindings();
            }
        });
        // Entries for statistics:
        viewModel.getLastWorkoutUnit().observe(this, (@Nullable WorkoutUnitEntity workoutUnit) ->
        {
            if (workoutUnit != null)
            {
                binding.setLastWorkoutDate(SimpleDateFormat.getDateInstance().format(workoutUnit.getDate()));
                binding.executePendingBindings();
            }
        });
        viewModel.getAllDatedWorkoutUnits().observe(this, (@Nullable List<WorkoutUnitEntity> workoutUnits) ->
        {
            if (workoutUnits != null)
            {
                binding.setTotalWorkoutCount(String.valueOf(Math.max(0, workoutUnits.size() - 1)));
                float averageInterval = 0F;
                for (int i = 1; i < workoutUnits.size() - 1; i++)  // Start with second entry for diff and skip last entry because it isn't finished
                {
                    averageInterval += TimeUnit.DAYS.convert(workoutUnits.get(i).getDate().getTime() - workoutUnits.get(i - 1).getDate().getTime(), TimeUnit.MILLISECONDS);
                }
                final int intervalCount = workoutUnits.size() - 2;
                binding.setAverageInterval(getString(R.string.t_averageIntervalValue, intervalCount > 0 ? averageInterval / intervalCount : 0F));
                binding.executePendingBindings();
            }
        });
    }

    /* Is called every time the activity is recreated (eg. when rotating the screen) */
    @SuppressLint("NotifyDataSetChanged")
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        currentThemeId = getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(PREFS_KEY_THEME_ID, currentThemeId);
        isWeightUnitLbs = getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(PREFS_KEY_WEIGHT_UNIT_LBS, isWeightUnitLbs);
        updateTheme();
        binding = DataBindingUtil.setContentView(this, R.layout.workout_screen);
        // Create a ViewModel the first time the system calls an activity's onCreate() method.
        // Recreated activities receive the same ExerciseListViewModel instance created by the first activity.
        // "this" activity is the ViewModelStoreOwner of the view model, thus the recycling is linked between these two.
        viewModel = new ViewModelProvider(this).get(MainViewModel.class);
        // Setup recycle view adapter:
        pictureLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), this::addPickedPicture);
        databaseExportLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument(DATABASE_EXPORT_MIME_TYPE)
        {
            @Override
            public @NonNull Intent createIntent(@NonNull Context context, @NonNull String fileName)
            {
                return super.createIntent(context, fileName).putExtra(DocumentsContract.EXTRA_INITIAL_URI, DOWNLOAD_FOLDER_URI);
            }
        }, this::exportDatabase);
        databaseImportLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::showImportDatabaseDialog);
        adapter = new ExerciseInfoAdapter(this::updateFinishedExercises, this::setEditTextFocusInExercisesBoard, this::storeExerciseInfo, this::pickPicture, this::showRemovePictureDialog);
        binding.exercisesBoard.setAdapter(adapter);
        binding.exercisesBoard.setLayoutManager(new LinearLayoutManager(this));
        binding.exercisesBoard.addOnScrollListener(new RecyclerView.OnScrollListener()
        {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy)
            {
                super.onScrolled(recyclerView, dx, dy);
                updateUnfinishedIndicators();
            }
        });
        // Setup spinner adapters:
        studioSpinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new ArrayList<>());
        studioSpinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.studioSpinner.setAdapter(studioSpinnerAdapter);
        workoutSpinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new ArrayList<>());
        workoutSpinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.workoutSpinner.setAdapter(workoutSpinnerAdapter);
        // Setup layout data binding and add listeners and observers:
        binding.setIsTopBoxMinimized(true);
        binding.setIsDebugModeActive(DEBUG_MODE_ACTIVE);
        binding.setIsWeightUnitLbs(isWeightUnitLbs);
        updateEditMode();
        binding.studioSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener()
        {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id)
            {
                final String selectedStudio = (String)parent.getItemAtPosition(position);
                final WorkoutUnitEntity currentWorkoutUnit = (WorkoutUnitEntity)binding.getWorkoutUnit();
                if (currentWorkoutUnit != null && Objects.equals(selectedStudio, currentWorkoutUnit.getStudio()))
                {
                    return;
                }
                // Change to new workout:
                DataRepository.executeOnceForLiveData(viewModel.getNewestWorkoutUnit(selectedStudio), baseWorkoutUnit ->
                {
                    assert baseWorkoutUnit != null : "object cannot be null";
                    viewModel.changeWorkout(baseWorkoutUnit);
                });
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        binding.workoutSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener()
        {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id)
            {
                final String selectedWorkout = (String)parent.getItemAtPosition(position);
                final WorkoutUnitEntity currentWorkoutUnit = (WorkoutUnitEntity)binding.getWorkoutUnit();
                if (currentWorkoutUnit != null && Objects.equals(selectedWorkout, currentWorkoutUnit.getName()))
                {
                    return;
                }
                if (currentWorkoutUnit == null) { return; }
                // Change to new workout:
                DataRepository.executeOnceForLiveData(viewModel.getNewestWorkoutUnit(currentWorkoutUnit.getStudio(), selectedWorkout), baseWorkoutUnit ->
                {
                    assert baseWorkoutUnit != null : "object cannot be null";
                    viewModel.changeWorkout(baseWorkoutUnit);
                });
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        binding.optionsButton.setOnClickListener((View view) -> binding.setIsTopBoxMinimized(!binding.getIsTopBoxMinimized()));
        binding.unfinishedAboveIndicator.setOnClickListener((View view) -> scrollToOutermostUnfinishedExercise(true));
        binding.unfinishedBelowIndicator.setOnClickListener((View view) -> scrollToOutermostUnfinishedExercise(false));
        binding.nextUnfinishedAbovePreview.cardContent.setOnClickListener((View view) -> scrollToExercise(nextUnfinishedAbovePosition));
        binding.nextUnfinishedAbovePreview.exerciseNameField.setOnClickListener((View view) -> scrollToExercise(nextUnfinishedAbovePosition));
        binding.nextUnfinishedAbovePreview.exerciseTokenField.setOnClickListener((View view) -> scrollToExercise(nextUnfinishedAbovePosition));
        binding.nextUnfinishedBelowPreview.cardContent.setOnClickListener((View view) -> scrollToExercise(nextUnfinishedBelowPosition));
        binding.nextUnfinishedBelowPreview.exerciseNameField.setOnClickListener((View view) -> scrollToExercise(nextUnfinishedBelowPosition));
        binding.nextUnfinishedBelowPreview.exerciseTokenField.setOnClickListener((View view) -> scrollToExercise(nextUnfinishedBelowPosition));
        binding.studioText.setOnFocusChangeListener(this::setEditTextFocusInTopBox);
        binding.workoutText.setOnFocusChangeListener(this::setEditTextFocusInTopBox);
        binding.workoutDateText.setOnFocusChangeListener(this::setEditTextFocusInTopBox);
        binding.workoutDescriptionText.setOnFocusChangeListener(this::setEditTextFocusInTopBox);
        binding.editModeButton.setOnClickListener((View view) ->
        {
            isEditModeActive = !isEditModeActive;
            if (!isEditModeActive)
            {
                final var currentWorkoutUnit = (WorkoutUnitEntity)binding.getWorkoutUnit();
                final var currentExerciseSets = adapter.getExerciseSets();
                currentWorkoutUnit.setExerciseNames(WorkoutUnitEntity.exerciseSets2exerciseNames(currentExerciseSets));
                viewModel.storeExerciseInfo(adapter.getExerciseInfo());
                viewModel.storeWorkout(currentWorkoutUnit, currentExerciseSets);
                // Update spinner entries in case studio or workout name was changed in edit mode:
                final String newStudio = currentWorkoutUnit.getStudio();
                final String newName = currentWorkoutUnit.getName();
                if (studioSpinnerAdapter.getPosition(newStudio) < 0)
                {
                    studioSpinnerAdapter.add(newStudio);
                    studioSpinnerAdapter.notifyDataSetChanged();
                }
                binding.studioSpinner.setSelection(studioSpinnerAdapter.getPosition(newStudio));
                if (workoutSpinnerAdapter.getPosition(newName) < 0)
                {
                    workoutSpinnerAdapter.add(newName);
                    workoutSpinnerAdapter.notifyDataSetChanged();
                }
                binding.workoutSpinner.setSelection(workoutSpinnerAdapter.getPosition(newName));
            }
            updateFinishedExercises();
            updateEditMode();
        });
        binding.themeButton.setOnClickListener((View view) ->
        {
            currentThemeId += 1;
            updateTheme();
            final var editor = getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit();
            editor.putInt(PREFS_KEY_THEME_ID, currentThemeId);
            editor.apply();
        });
        binding.weightUnitButton.setOnClickListener((View view) ->
        {
            isWeightUnitLbs = !isWeightUnitLbs;
            getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(PREFS_KEY_WEIGHT_UNIT_LBS, isWeightUnitLbs).apply();
            binding.setIsWeightUnitLbs(isWeightUnitLbs);
            adapter.notifyDataSetChanged();
        });
        binding.exportDatabaseButton.setOnClickListener((View view) ->
        {
            binding.getRoot().requestFocus();  // Stores remarks that are still being edited
            databaseExportLauncher.launch(DATABASE_FILE_NAME_PREFIX + LocalDate.now() + DATABASE_FILE_EXTENSION);
        });
        binding.importDatabaseButton.setOnClickListener((View view) ->
        {
            binding.getRoot().requestFocus();  // Prevents that a later focus loss stores old remarks into the imported database
            databaseImportLauncher.launch(new String[]{DATABASE_IMPORT_MIME_TYPE});
        });
        binding.addExerciseButton.setOnClickListener((View view) ->
        {
            // Build list of existing exercises not in current workout:
            final List<String> currentExerciseNames = adapter.getExerciseInfo().stream().map(ExerciseInfoEntity::getName).collect(Collectors.toList());
            DataRepository.executeOnceForLiveData(viewModel.getAllExerciseInfo(), allExerciseInfo ->
            {
                assert allExerciseInfo != null : "object cannot be null";
                final List<String> addableExerciseNames = allExerciseInfo.stream().map(ExerciseInfoEntity::getName).filter(name -> !currentExerciseNames.contains(name) && !name.startsWith(ExerciseInfoEntity.NEW_EXERCISE_NAME_PREFIX)).collect(Collectors.toList());
                final List<String> menuItems = new ArrayList<>();
                menuItems.add(getString(R.string.t_addExerciseButton));
                addableExerciseNames.forEach(name -> menuItems.add(getString(R.string.t_addExistingExerciseItem, name)));
                menuItems.add(getString(android.R.string.cancel));
                // Show dialog with exercise list:
                AlertDialog.Builder builder = new AlertDialog.Builder(this);
                final ArrayAdapter<String> menuAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, menuItems);
                final boolean[] longPressTriggered = {false};
                final int[] longPressItemPosition = {AdapterView.INVALID_POSITION};
                final Handler longPressHandler = new Handler(Looper.getMainLooper());
                builder.setAdapter(menuAdapter, (dialogInterface, selectedIndex) ->
                {
                    if (!longPressTriggered[0])
                    {
                        if (selectedIndex == 0)
                        {
                            addNewExercise();
                        }
                        else if (selectedIndex < menuItems.size() - 1)
                        {
                            addExistingExercise(addableExerciseNames.get(selectedIndex - 1));
                        }
                    }
                });
                AlertDialog dialog = builder.create();
                dialog.show();
                // Set up long press detection for exercise removal:
                dialog.getListView().setOnTouchListener((v, event) ->
                {
                    switch (event.getAction())
                    {
                        case MotionEvent.ACTION_DOWN:
                            longPressTriggered[0] = false;
                            longPressItemPosition[0] = dialog.getListView().pointToPosition((int)event.getX(), (int)event.getY());
                            if (longPressItemPosition[0] > 0 && longPressItemPosition[0] < menuItems.size() - 1)
                            {
                                longPressHandler.postDelayed(() ->
                                {
                                    longPressTriggered[0] = true;
                                    dialog.dismiss();
                                    showRemoveExerciseDialog(addableExerciseNames.get(longPressItemPosition[0] - 1));
                                }, LONG_PRESS_DURATION_MS);
                            }
                            break;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            longPressHandler.removeCallbacksAndMessages(null);
                            break;
                        case MotionEvent.ACTION_MOVE:
                            if (dialog.getListView().pointToPosition((int)event.getX(), (int)event.getY()) != longPressItemPosition[0])
                            {
                                longPressHandler.removeCallbacksAndMessages(null);
                                longPressItemPosition[0] = AdapterView.INVALID_POSITION;
                            }
                            break;
                    }
                    return false;
                });
            });
        });
        binding.finishButton.setOnClickListener((View view) ->
        {
            if (adapter.getExerciseSets().stream().filter(ExerciseSetEntity::isDone).count() < WorkoutUnitEntity.exerciseNames2Amount(binding.getWorkoutUnit().getExerciseNames()))
            {
                AlertDialog.Builder builder = new AlertDialog.Builder(this);
                builder.setTitle(R.string.t_incompleteWorkoutDialogTitle);
                builder.setMessage(R.string.t_incompleteWorkoutDialogMessage);
                builder.setIcon(android.R.drawable.ic_dialog_alert);
                builder.setPositiveButton(android.R.string.yes, (dialog, whichButton) -> finishWorkout());
                builder.setNegativeButton(android.R.string.no, null);
                builder.show();
            }
            else
            {
                finishWorkout();
            }
        });
        subscribeUi();
        // Add debugging button listeners:
        // (Buttons only visible in debugging build)
        binding.debugPrintLogButton.setOnClickListener((View view) -> viewModel.printDebugLog());
        binding.debugNextLogModeButton.setOnClickListener((View view) ->
        {
            debugLogMode = debugLogMode.getNext();
            Log.i("debugNextLogModeButton", "Changed debug mode to " + debugLogMode);
        });
        binding.debugRemoveWorkoutUnitsButton.setOnClickListener((View view) -> viewModel.removeAllWorkoutUnits());
    }
}