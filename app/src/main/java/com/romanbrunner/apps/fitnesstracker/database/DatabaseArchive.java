package com.romanbrunner.apps.fitnesstracker.database;

import androidx.annotation.NonNull;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;


/* Zip archive with the database as readable JSON file and the exercise pictures in a subfolder. */
class DatabaseArchive
{
    // --------------------
    // Data code
    // --------------------

    static final String JSON_ENTRY_NAME = "database.json";
    static final String PICTURE_ENTRY_PREFIX = ExerciseInfoEntity.PICTURES_DIRECTORY + "/";


    // --------------------
    // Functional code
    // --------------------

    interface PictureSource
    {
        InputStream open(String pictureName) throws IOException;
    }

    private DatabaseArchive() {}

    private static InputStream openEntry(@NonNull ZipFile archive, @NonNull String entryName) throws IOException
    {
        final ZipEntry entry = archive.getEntry(entryName);
        if (entry == null) { throw new FileNotFoundException(entryName); }
        return archive.getInputStream(entry);
    }

    /* Returns the pictures that could not be added with their failure reason. */
    static Map<String, IOException> write(@NonNull File archiveFile, @NonNull String jsonText, @NonNull Set<String> pictureNames, @NonNull PictureSource pictureSource) throws IOException
    {
        final Map<String, IOException> failures = new LinkedHashMap<>();
        final Path temporaryPicture = Files.createTempFile(Objects.requireNonNull(archiveFile.getParentFile()).toPath(), null, null);  // Keeps partially readable pictures out of the archive
        try (var output = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(archiveFile))))
        {
            output.putNextEntry(new ZipEntry(JSON_ENTRY_NAME));
            output.write(jsonText.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
            for (String pictureName : pictureNames)
            {
                try (var input = pictureSource.open(pictureName))
                {
                    Files.copy(input, temporaryPicture, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (IOException exception)
                {
                    failures.put(pictureName, exception);
                    continue;
                }
                output.putNextEntry(new ZipEntry(PICTURE_ENTRY_PREFIX + pictureName));
                Files.copy(temporaryPicture, output);
                output.closeEntry();
            }
        }
        return failures;
    }

    static String readJson(@NonNull File archiveFile) throws IOException
    {
        try (var archive = new ZipFile(archiveFile); var reader = new BufferedReader(new InputStreamReader(openEntry(archive, JSON_ENTRY_NAME), StandardCharsets.UTF_8)))
        {
            return reader.lines().collect(Collectors.joining());
        }
    }

    /* Extracts the requested pictures and returns the ones that could not be extracted with their failure reason. */
    static Map<String, IOException> extractPictures(@NonNull File archiveFile, @NonNull File filesDirectory, @NonNull Set<String> pictureNames) throws IOException
    {
        final Map<String, IOException> failures = new LinkedHashMap<>();
        Files.createDirectories(new File(filesDirectory, ExerciseInfoEntity.PICTURES_DIRECTORY).toPath());
        try (var archive = new ZipFile(archiveFile))
        {
            for (String pictureName : pictureNames)
            {
                final Path picture = ExerciseInfoEntity.pictureName2File(filesDirectory, pictureName).toPath();
                try (var input = openEntry(archive, PICTURE_ENTRY_PREFIX + pictureName))
                {
                    Files.copy(input, picture, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (IOException exception)
                {
                    failures.put(pictureName, exception);
                    Files.deleteIfExists(picture);
                }
            }
        }
        return failures;
    }
}
