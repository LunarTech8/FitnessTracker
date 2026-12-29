package com.romanbrunner.apps.fitnesstracker.database;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;


public class DatabaseTransfer
{
    // --------------------
    // Data code
    // --------------------

    private static final String FILE_MODE_OVERWRITE = "wt";
    private static final String TEMPORARY_DIRECTORY_PREFIX = "database_transfer";
    private static final String TEMPORARY_ARCHIVE_NAME = "archive.zip";


    // --------------------
    // Functional code
    // --------------------

    private final Context context;
    private final Uri archiveUri;
    private final boolean isExport;
    private final Set<String> pictureNames = new LinkedHashSet<>();
    private final Set<String> missingPictureNames = new LinkedHashSet<>();
    private DatabaseJson.Content content;
    private File temporaryDirectory;
    private boolean isTargetChanged = false;

    public DatabaseTransfer(@NonNull Context context, @NonNull Uri archiveUri, boolean isExport)
    {
        this.context = context.getApplicationContext();
        this.archiveUri = archiveUri;
        this.isExport = isExport;
    }

    private void setContent(@NonNull DatabaseJson.Content content)
    {
        this.content = content;
        content.exerciseInfo.forEach(exerciseInfo -> pictureNames.addAll(ExerciseInfoEntity.pictures2List(exerciseInfo.getPictures())));
    }

    private File createTemporaryArchiveFile() throws IOException
    {
        temporaryDirectory = Files.createTempDirectory(context.getCacheDir().toPath(), TEMPORARY_DIRECTORY_PREFIX).toFile();
        return new File(temporaryDirectory, TEMPORARY_ARCHIVE_NAME);
    }

    private void deleteTemporaryFiles()
    {
        if (temporaryDirectory == null) { return; }
        try (var paths = Files.walk(temporaryDirectory.toPath()))
        {
            for (Path path : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList()))
            {
                Files.delete(path);
            }
        }
        catch (IOException exception)
        {
            Log.w("deleteTemporaryFiles", "Could not delete " + temporaryDirectory, exception);
        }
    }

    private boolean isPictureAvailable(@NonNull String pictureName)
    {
        try (var ignored = ExerciseInfoEntity.openPicture(context, pictureName))
        {
            return true;
        }
        catch (IOException exception)
        {
            return false;
        }
    }

    private boolean isTargetEmpty()
    {
        try (Cursor cursor = context.getContentResolver().query(archiveUri, new String[]{OpenableColumns.SIZE}, null, null, null))
        {
            return cursor != null && cursor.moveToFirst() && !cursor.isNull(0) && cursor.getLong(0) == 0;
        }
    }

    public void prepareExport(@NonNull DatabaseJson.Content content) throws IOException, JSONException
    {
        setContent(content);
        final Map<String, IOException> failures = DatabaseArchive.write(createTemporaryArchiveFile(), DatabaseJson.content2Json(content), pictureNames, (String pictureName) -> ExerciseInfoEntity.openPicture(context, pictureName));
        failures.forEach((String pictureName, IOException exception) -> Log.w("prepareExport", "Could not export picture " + pictureName, exception));
        missingPictureNames.addAll(failures.keySet());
    }

    public void prepareImport() throws IOException, JSONException
    {
        final File archiveFile = createTemporaryArchiveFile();
        try (var input = Objects.requireNonNull(context.getContentResolver().openInputStream(archiveUri)))
        {
            Files.copy(input, archiveFile.toPath());
        }
        setContent(DatabaseJson.json2Content(DatabaseArchive.readJson(archiveFile)));
        final Map<String, IOException> failures = DatabaseArchive.extractPictures(archiveFile, temporaryDirectory, pictureNames);
        failures.forEach((String pictureName, IOException exception) -> Log.w("prepareImport", "Could not import picture " + pictureName, exception));
        failures.keySet().stream().filter(pictureName -> !isPictureAvailable(pictureName)).forEach(missingPictureNames::add);
    }

    public void writeTarget() throws IOException
    {
        isTargetChanged = true;
        try (var output = Objects.requireNonNull(context.getContentResolver().openOutputStream(archiveUri, FILE_MODE_OVERWRITE)))
        {
            Files.copy(new File(temporaryDirectory, TEMPORARY_ARCHIVE_NAME).toPath(), output);
        }
        deleteTemporaryFiles();
    }

    /* Has to be called inside of a transaction so that a failure leaves the database unchanged. */
    public void importInto(@NonNull AppDatabase database) throws IOException, JSONException
    {
        unlinkMissingPictures();
        DatabaseJson.replaceContent(database, content);
        storePictures();
        deleteTemporaryFiles();
    }

    private void unlinkMissingPictures()
    {
        for (ExerciseInfoEntity exerciseInfo : content.exerciseInfo)
        {
            final List<String> pictures = ExerciseInfoEntity.pictures2List(exerciseInfo.getPictures());
            if (pictures.removeAll(missingPictureNames)) { exerciseInfo.setPictures(String.join(ExerciseInfoEntity.PICTURES_DELIMITER, pictures)); }
        }
    }

    private void storePictures() throws IOException
    {
        Files.createDirectories(new File(context.getFilesDir(), ExerciseInfoEntity.PICTURES_DIRECTORY).toPath());
        for (String pictureName : pictureNames)
        {
            final File importedPicture = ExerciseInfoEntity.pictureName2File(temporaryDirectory, pictureName);
            if (!importedPicture.isFile()) { continue; }
            Files.move(importedPicture.toPath(), ExerciseInfoEntity.pictureName2File(context.getFilesDir(), pictureName).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /* Removes everything that was created by an aborted or failed transfer. */
    public void discard() throws IOException
    {
        deleteTemporaryFiles();
        if (isExport && (isTargetChanged || isTargetEmpty())) { DocumentsContract.deleteDocument(context.getContentResolver(), archiveUri); }
    }

    public boolean isExport()
    {
        return isExport;
    }

    public int getPictureCount()
    {
        return pictureNames.size();
    }

    public int getMissingPictureCount()
    {
        return missingPictureNames.size();
    }
}
