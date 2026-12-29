package com.romanbrunner.apps.fitnesstracker.database;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;


public class DatabaseArchiveTest
{
    // --------------------
    // Data code
    // --------------------

    private static final String JSON_TEXT = "{\"name\": \"Rückenstrecker\"}";


    // --------------------
    // Functional code
    // --------------------

    @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();
    private File archiveFile;
    private File targetDirectory;

    @Before
    public void setUp() throws IOException
    {
        archiveFile = new File(temporaryFolder.newFolder("source"), "archive.zip");
        targetDirectory = temporaryFolder.newFolder("target");
    }

    private static Set<String> setOf(String... names)
    {
        return new LinkedHashSet<>(Arrays.asList(names));
    }

    private static InputStream openPicture(String name) throws IOException
    {
        if (name.startsWith("gone")) { throw new FileNotFoundException(name); }
        return new ByteArrayInputStream(name.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] readTarget(String name) throws IOException
    {
        return Files.readAllBytes(ExerciseInfoEntity.pictureName2File(targetDirectory, name).toPath());
    }

    @Test
    public void contentSurvivesRoundTrip() throws IOException
    {
        assertTrue(DatabaseArchive.write(archiveFile, JSON_TEXT, setOf("a.jpg", "b.jpg"), DatabaseArchiveTest::openPicture).isEmpty());
        assertEquals(JSON_TEXT, DatabaseArchive.readJson(archiveFile));
        assertTrue(DatabaseArchive.extractPictures(archiveFile, targetDirectory, setOf("a.jpg", "b.jpg")).isEmpty());
        assertArrayEquals("a.jpg".getBytes(StandardCharsets.UTF_8), readTarget("a.jpg"));
        assertArrayEquals("b.jpg".getBytes(StandardCharsets.UTF_8), readTarget("b.jpg"));
    }

    @Test
    public void archiveHasReadableLayout() throws IOException
    {
        DatabaseArchive.write(archiveFile, JSON_TEXT, setOf("a.jpg"), DatabaseArchiveTest::openPicture);
        try (var archive = new ZipFile(archiveFile))
        {
            assertEquals(Arrays.asList("database.json", "exercise_pictures/a.jpg"), archive.stream().map(entry -> entry.getName()).collect(Collectors.toList()));
        }
    }

    @Test
    public void unreadablePictureIsReportedAndSkipped() throws IOException
    {
        final Map<String, IOException> failures = DatabaseArchive.write(archiveFile, JSON_TEXT, setOf("gone.jpg", "a.jpg"), DatabaseArchiveTest::openPicture);
        assertEquals(setOf("gone.jpg"), failures.keySet());
        assertEquals(setOf("gone.jpg"), DatabaseArchive.extractPictures(archiveFile, targetDirectory, setOf("gone.jpg", "a.jpg")).keySet());
        assertArrayEquals("a.jpg".getBytes(StandardCharsets.UTF_8), readTarget("a.jpg"));
    }

    @Test
    public void partiallyReadablePictureIsNotArchived() throws IOException
    {
        DatabaseArchive.write(archiveFile, JSON_TEXT, setOf("broken.jpg"), name -> new InputStream()
        {
            private int remainingBytes = 10;
            @Override
            public int read() throws IOException
            {
                if (remainingBytes-- == 0) { throw new IOException("broken"); }
                return 1;
            }
        });
        assertEquals(setOf("broken.jpg"), DatabaseArchive.extractPictures(archiveFile, targetDirectory, setOf("broken.jpg")).keySet());
        assertFalse(ExerciseInfoEntity.pictureName2File(targetDirectory, "broken.jpg").exists());
    }

    @Test
    public void archiveWithoutPicturesIsReadable() throws IOException
    {
        DatabaseArchive.write(archiveFile, JSON_TEXT, Collections.emptySet(), DatabaseArchiveTest::openPicture);
        assertEquals(JSON_TEXT, DatabaseArchive.readJson(archiveFile));
    }

    @Test
    public void foreignFilesAreRejected() throws IOException
    {
        Files.write(archiveFile.toPath(), JSON_TEXT.getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> DatabaseArchive.readJson(archiveFile));
    }
}
