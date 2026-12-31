package com.romanbrunner.apps.fitnesstracker.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.romanbrunner.apps.fitnesstracker.AppExecutors;
import com.romanbrunner.apps.fitnesstracker.model.ExerciseSide;

import java.util.ArrayList;
import java.util.List;


@Database(entities = {WorkoutUnitEntity.class, ExerciseSetEntity.class, ExerciseInfoEntity.class}, version = 7)
@TypeConverters(DateConverter.class)
public abstract class AppDatabase extends RoomDatabase
{
    // --------------------
    // Data code
    // --------------------

    private final static String DATABASE_NAME = "fitness-tracker-database";
    private static final Migration MIGRATION_1_2 = new Migration(1, 2)
    {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database)
        {
            insertDefaultWorkoutInfo(database);
            insertDefaultExerciseInfo(database);
        }
    };
    private static final Migration MIGRATION_2_3 = new Migration(2, 3)
    {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database)
        {
            database.execSQL("ALTER TABLE `workoutInfo` RENAME TO `workoutInfo_old`");
            database.execSQL("CREATE TABLE `workoutInfo` (`name` TEXT NOT NULL, `version` INTEGER NOT NULL, `description` TEXT, `exerciseNames` TEXT, PRIMARY KEY(`name`, `version`))");
            database.execSQL("INSERT INTO `workoutInfo` (`name`, `version`, `description`, `exerciseNames`) SELECT `name`, `version`, `description`, `exerciseInfoNames` FROM `workoutInfo_old`");
            database.execSQL("UPDATE `workoutInfo` SET `exerciseNames` = REPLACE(`exerciseNames`, '" + WorkoutUnitEntity.EXERCISE_NAMES_DELIMITER + "', '" + WorkoutUnitEntity.EXERCISE_NAMES_SEPARATOR + "1" + WorkoutUnitEntity.EXERCISE_NAMES_DELIMITER + "')");
            database.execSQL("DROP TABLE `workoutInfo_old`");
        }
    };
    private static final Migration MIGRATION_3_4 = new Migration(3, 4)
    {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database)
        {
            database.execSQL("ALTER TABLE `workoutInfo` RENAME TO `workoutInfo_old`");
            database.execSQL("ALTER TABLE `workoutUnits` RENAME TO `workoutUnits_old`");
            database.execSQL("CREATE TABLE `workoutInfo` (`studio` TEXT NOT NULL, `name` TEXT NOT NULL, `version` INTEGER NOT NULL, `description` TEXT, `exerciseNames` TEXT, PRIMARY KEY(`studio`, `name`, `version`))");
            database.execSQL("INSERT INTO `workoutInfo` (`studio`, `name`, `version`, `description`, `exerciseNames`) SELECT 'McFit', 'HIT full-body', `version`, 'High intensity training full-body', `exerciseNames` FROM `workoutInfo_old` WHERE `name` = 'HIT full-body (McFit)'");
            database.execSQL("INSERT INTO `workoutInfo` (`studio`, `name`, `version`, `description`, `exerciseNames`) SELECT 'Body+Souls', 'HIT full-body', 1, 'High intensity training full-body', `exerciseNames` FROM `workoutInfo_old` WHERE `name` = 'HIT full-body (Body+Souls)' AND `version` = 1");
            database.execSQL("INSERT INTO `workoutInfo` (`studio`, `name`, `version`, `description`, `exerciseNames`) SELECT 'Body+Souls', 'HIT full-body Bicycle', 1, 'High intensity training full-body with a bicycle tour as warm-up', `exerciseNames` FROM `workoutInfo_old` WHERE `name` = 'HIT full-body (Body+Souls)' AND `version` = 2");
            database.execSQL("CREATE TABLE `workoutUnits` (`id` INTEGER NOT NULL, `workoutInfoStudio` TEXT, `workoutInfoName` TEXT, `workoutInfoVersion` INTEGER NOT NULL, `date` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`workoutInfoStudio`, `workoutInfoName`, `workoutInfoVersion`) REFERENCES `workoutInfo`(`studio`, `name`, `version`) ON UPDATE NO ACTION ON DELETE CASCADE)");
            database.execSQL("CREATE INDEX `index_workoutUnits_workoutInfoStudio_workoutInfoName_workoutInfoVersion` ON `workoutUnits` (`workoutInfoStudio`, `workoutInfoName`, `workoutInfoVersion`)");
            database.execSQL("INSERT INTO `workoutUnits` (`id`, `workoutInfoStudio`, `workoutInfoName`, `workoutInfoVersion`, `date`) SELECT `id`, 'McFit', 'HIT full-body', `workoutInfoVersion`, `date` FROM `workoutUnits_old` WHERE `workoutInfoName` = 'HIT full-body (McFit)'");
            database.execSQL("INSERT INTO `workoutUnits` (`id`, `workoutInfoStudio`, `workoutInfoName`, `workoutInfoVersion`, `date`) SELECT `id`, 'Body+Souls', 'HIT full-body', 1, `date` FROM `workoutUnits_old` WHERE `workoutInfoName` = 'HIT full-body (Body+Souls)' AND `workoutInfoVersion` = 1");
            database.execSQL("INSERT INTO `workoutUnits` (`id`, `workoutInfoStudio`, `workoutInfoName`, `workoutInfoVersion`, `date`) SELECT `id`, 'Body+Souls', 'HIT full-body Bicycle', 1, `date` FROM `workoutUnits_old` WHERE `workoutInfoName` = 'HIT full-body (Body+Souls)' AND `workoutInfoVersion` = 2");
            database.execSQL("DROP TABLE `workoutInfo_old`");
            database.execSQL("DROP TABLE `workoutUnits_old`");
        }
    };
    private static final Migration MIGRATION_4_5 = new Migration(4, 5)
    {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database)
        {
            database.execSQL("ALTER TABLE `workoutInfo` RENAME TO `workoutInfo_old`");
            database.execSQL("ALTER TABLE `workoutUnits` RENAME TO `workoutUnits_old`");
            database.execSQL("ALTER TABLE `exerciseSets` RENAME TO `exerciseSets_old`");
            database.execSQL("CREATE TABLE `workoutUnits` (`date` INTEGER, `studio` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT, `exerciseNames` TEXT, PRIMARY KEY(`date`))");
            database.execSQL("INSERT INTO `workoutUnits` (`date`, `studio`, `name`, `description`, `exerciseNames`) SELECT `date`, `workoutInfoStudio`, `workoutInfoName`, '', '' FROM `workoutUnits_old`");
            database.execSQL("UPDATE `workoutUnits` SET `description` = (SELECT `description` FROM `workoutInfo_old` AS workoutInfo WHERE workoutInfo.`studio` = `workoutUnits`.`studio` AND workoutInfo.`name` = `workoutUnits`.`name`)");
            database.execSQL("UPDATE `workoutUnits` SET `exerciseNames` = (SELECT `exerciseNames` FROM `workoutInfo_old` AS workoutInfo WHERE workoutInfo.`studio` = `workoutUnits`.`studio` AND workoutInfo.`name` = `workoutUnits`.`name`)");
            database.execSQL("DROP INDEX `index_exerciseSets_exerciseInfoName`");
            database.execSQL("CREATE TABLE `exerciseSets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workoutUnitDate` INTEGER NOT NULL, `exerciseInfoName` TEXT NOT NULL, `repeats` INTEGER NOT NULL, `weight` REAL NOT NULL, `done` INTEGER NOT NULL, FOREIGN KEY(`workoutUnitDate`) REFERENCES `workoutUnits`(`date`) ON DELETE CASCADE, FOREIGN KEY(`exerciseInfoName`) REFERENCES `exerciseInfo`(`name`) ON DELETE RESTRICT)");
            database.execSQL("CREATE INDEX `index_exerciseSets_workoutUnitDate` ON `exerciseSets` (`workoutUnitDate`)");
            database.execSQL("CREATE INDEX `index_exerciseSets_exerciseInfoName` ON `exerciseSets` (`exerciseInfoName`)");
            database.execSQL("INSERT INTO `exerciseSets` (`id`, `workoutUnitDate`, `exerciseInfoName`, `repeats`, `weight`, `done`) SELECT `id`, (SELECT `date` FROM `workoutUnits_old` AS workoutUnits WHERE workoutUnits.`id` = `workoutUnitId`), `exerciseInfoName`, `repeats`, `weight`, `done` FROM `exerciseSets_old`");
            database.execSQL("DROP TABLE `workoutInfo_old`");
            database.execSQL("DROP TABLE `workoutUnits_old`");
            database.execSQL("DROP TABLE `exerciseSets_old`");
        }
    };
    private static final Migration MIGRATION_5_6 = new Migration(5, 6)
    {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database)
        {
            // Remove obsolete defaultValues column from exerciseInfo (SQLite doesn't support DROP COLUMN before 3.35.0):
            database.execSQL("CREATE TABLE `exerciseInfo_new` (`name` TEXT NOT NULL, `token` TEXT, `remarks` TEXT, PRIMARY KEY(`name`))");
            database.execSQL("INSERT INTO `exerciseInfo_new` (`name`, `token`, `remarks`) SELECT `name`, `token`, `remarks` FROM `exerciseInfo`");
            database.execSQL("DROP TABLE `exerciseInfo`");
            database.execSQL("ALTER TABLE `exerciseInfo_new` RENAME TO `exerciseInfo`");
            // Recreate foreign key index on exerciseSets that references exerciseInfo:
            database.execSQL("CREATE TABLE `exerciseSets_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workoutUnitDate` INTEGER, `exerciseInfoName` TEXT, `repeats` INTEGER NOT NULL, `weight` REAL NOT NULL, `done` INTEGER NOT NULL, FOREIGN KEY(`workoutUnitDate`) REFERENCES `workoutUnits`(`date`) ON DELETE CASCADE, FOREIGN KEY(`exerciseInfoName`) REFERENCES `exerciseInfo`(`name`) ON DELETE RESTRICT)");
            database.execSQL("INSERT INTO `exerciseSets_new` (`id`, `workoutUnitDate`, `exerciseInfoName`, `repeats`, `weight`, `done`) SELECT `id`, `workoutUnitDate`, `exerciseInfoName`, `repeats`, `weight`, `done` FROM `exerciseSets`");
            database.execSQL("DROP TABLE `exerciseSets`");
            database.execSQL("ALTER TABLE `exerciseSets_new` RENAME TO `exerciseSets`");
            database.execSQL("CREATE INDEX `index_exerciseSets_workoutUnitDate` ON `exerciseSets` (`workoutUnitDate`)");
            database.execSQL("CREATE INDEX `index_exerciseSets_exerciseInfoName` ON `exerciseSets` (`exerciseInfoName`)");
        }
    };
    private static final Migration MIGRATION_6_7 = new Migration(6, 7)
    {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database)
        {
            database.execSQL("ALTER TABLE `exerciseInfo` ADD COLUMN `pictures` TEXT");
            database.execSQL("ALTER TABLE `exerciseSets` RENAME TO `exerciseSets_old`");
            database.execSQL("ALTER TABLE `workoutUnits` RENAME TO `workoutUnits_old`");
            database.execSQL("CREATE TABLE `workoutUnits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` INTEGER, `studio` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT, `exerciseNames` TEXT)");
            database.execSQL("CREATE UNIQUE INDEX `index_workoutUnits_date` ON `workoutUnits` (`date`)");
            database.execSQL("INSERT INTO `workoutUnits` (`date`, `studio`, `name`, `description`, `exerciseNames`) SELECT `date`, `studio`, `name`, `description`, `exerciseNames` FROM `workoutUnits_old`");
            database.execSQL("INSERT INTO `workoutUnits` (`date`, `studio`, `name`, `description`, `exerciseNames`) SELECT NULL, source.`studio`, source.`name`, source.`description`, source.`exerciseNames` FROM `workoutUnits_old` AS source WHERE source.`date` = (SELECT MAX(latest.`date`) FROM `workoutUnits_old` AS latest WHERE latest.`studio` = source.`studio` AND latest.`name` = source.`name`)");
            database.execSQL("CREATE TABLE `exerciseSets_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workoutUnitId` INTEGER, `exerciseInfoName` TEXT, `repeats` INTEGER NOT NULL, `weight` REAL NOT NULL, `side` TEXT NOT NULL, `done` INTEGER NOT NULL, FOREIGN KEY(`workoutUnitId`) REFERENCES `workoutUnits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`exerciseInfoName`) REFERENCES `exerciseInfo`(`name`) ON UPDATE NO ACTION ON DELETE RESTRICT)");
            database.execSQL("INSERT INTO `exerciseSets_new` (`id`, `workoutUnitId`, `exerciseInfoName`, `repeats`, `weight`, `side`, `done`) SELECT oldSet.`id`, (SELECT `id` FROM `workoutUnits` WHERE `date` = oldSet.`workoutUnitDate`), oldSet.`exerciseInfoName`, oldSet.`repeats`, oldSet.`weight`, 'BOTH', oldSet.`done` FROM `exerciseSets_old` AS oldSet");
            database.execSQL("INSERT INTO `exerciseSets_new` (`workoutUnitId`, `exerciseInfoName`, `repeats`, `weight`, `side`, `done`) SELECT template.`id`, oldSet.`exerciseInfoName`, oldSet.`repeats`, oldSet.`weight`, 'BOTH', oldSet.`done` FROM `workoutUnits` AS template JOIN `workoutUnits_old` AS source ON template.`date` IS NULL AND template.`studio` = source.`studio` AND template.`name` = source.`name` AND source.`date` = (SELECT MAX(latest.`date`) FROM `workoutUnits_old` AS latest WHERE latest.`studio` = source.`studio` AND latest.`name` = source.`name`) JOIN `exerciseSets_old` AS oldSet ON oldSet.`workoutUnitDate` = source.`date`");
            database.execSQL("DROP TABLE `exerciseSets_old`");
            database.execSQL("DROP TABLE `workoutUnits_old`");
            database.execSQL("ALTER TABLE `exerciseSets_new` RENAME TO `exerciseSets`");
            database.execSQL("CREATE INDEX `index_exerciseSets_workoutUnitId` ON `exerciseSets` (`workoutUnitId`)");
            database.execSQL("CREATE INDEX `index_exerciseSets_exerciseInfoName` ON `exerciseSets` (`exerciseInfoName`)");
            insertDefaultPictures(database);
        }
    };


    /* Adds missing defaults to existing version 1 records. */
    private static void insertDefaultWorkoutInfo(@NonNull SupportSQLiteDatabase database)
    {
        final String delimiter = WorkoutUnitEntity.EXERCISE_NAMES_DELIMITER;
        String exerciseInfoNames;
        exerciseInfoNames = "Cross-Walker (Legacy)" + delimiter;
        exerciseInfoNames += "Negativ-Crunch (Legacy)" + delimiter;
        exerciseInfoNames += "Klimmzug breit zur Brust (Legacy)" + delimiter;
        exerciseInfoNames += "Beinstrecker (Legacy)" + delimiter;
        exerciseInfoNames += "Beinbeuger (Legacy)" + delimiter;
        exerciseInfoNames += "Butterfly (Legacy)" + delimiter;
        exerciseInfoNames += "Wadenheben an der Beinpresse (Legacy)" + delimiter;
        exerciseInfoNames += "Duale Schrägband-Drückmaschine (Legacy)" + delimiter;
        exerciseInfoNames += "Bizepsmaschine (Legacy)" + delimiter;
        exerciseInfoNames += "Pushdown am Kabelzug" + delimiter;
        exerciseInfoNames += "Rückenstrecker (Legacy)" + delimiter;
        exerciseInfoNames += "Crunch Bauchbank (Legacy)" + delimiter;
        database.execSQL("INSERT OR IGNORE INTO `workoutInfo` (`name`, `version`, `description`, `exerciseInfoNames`) VALUES('HIT full-body (McFit)', 1, 'High intensity training full-body at McFit', '" + exerciseInfoNames + "')");
        exerciseInfoNames = "Cross-Walker (Legacy)" + delimiter;
        exerciseInfoNames += "Klimmzug breit zur Brust (Legacy)" + delimiter;
        exerciseInfoNames += "Beinstrecker (Legacy)" + delimiter;
        exerciseInfoNames += "Beinbeuger (Legacy)" + delimiter;
        exerciseInfoNames += "Butterfly (Legacy)" + delimiter;
        exerciseInfoNames += "Wadenheben an der Beinpresse (Legacy)" + delimiter;
        exerciseInfoNames += "Duale Schrägband-Drückmaschine (Legacy)" + delimiter;
        exerciseInfoNames += "Bizepsmaschine (Legacy)" + delimiter;
        exerciseInfoNames += "Pushdown am Kabelzug" + delimiter;
        exerciseInfoNames += "Rückenstrecker (Legacy)" + delimiter;
        exerciseInfoNames += "Crunch Bauchbank (Legacy)" + delimiter;
        database.execSQL("INSERT OR IGNORE INTO `workoutInfo` (`name`, `version`, `description`, `exerciseInfoNames`) VALUES('HIT full-body (Body+Souls)', 1, 'High intensity training full-body at Body+Souls', '" + exerciseInfoNames + "')");
    }

    private static void insertDefaultExerciseInfo(@NonNull SupportSQLiteDatabase database)
    {
        // Legacy:
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Cross-Walker (Legacy)', '', 'Laufwiderstand: 10; Repeats in Minuten')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Negativ-Crunch (Legacy)', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Klimmzug breit zur Brust (Legacy)', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinstrecker (Legacy)', 'E04', 'Fuß: 3; Beine: 11; Sitz: 1,5')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinbeuger (Legacy)', 'E05', 'Fuß: 6; Beine: 12')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Butterfly (Legacy)', 'A02', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Wadenheben an der Beinpresse (Legacy)', 'E01', 'Rücken: 2; Sitz: 5')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Duale Schrägband-Drückmaschine (Legacy)', 'C02', 'Sitz: 1')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Bizepsmaschine (Legacy)', 'D01', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Pushdown am Kabelzug (Legacy)', 'B06', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Rückenstrecker (Legacy)', 'B03', 'Beine: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Crunch Bauchbank (Legacy)', 'F01', 'Beine: 3')");
        // Body+Souls:
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('FAHRRAD', '', 'Seat: 16; Resistance: 10; >29 km/h; Repeats in minutes')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('CROSS WALKER', '', 'Resistance: 10; >12.5 km/h; Repeats in minutes')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('KLIMMZUG VORNE', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('PUSHDOWN AM KABELZUG', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BEINBEUGER', '152', 'Seat: 5; Feet: 3; Legs: 2; Thighs: 3')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BEINSTRECKER', '151', 'Feet: 1; Back: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BEINHEBEN AN DER STANGE', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BUTTERFLY', '141', 'Seat: 5; Arms: 1')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('LATZUG', '142', 'Seat: 5; Legs: 2')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('SCHULTERPRESSE', '142', 'Seat: 5; Handhold: Inner')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('ADDUKTOR', '154', 'Seat: 3; Legs: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('ABDUKTOR', '155', 'Seat: 3; Legs: 1')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BIZEPSMASCHINE', '145', 'Seat: 5')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BEINBEUGER LIEGEND', '153', 'Feet: 1; Legs: 5')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('BEINPRESSE', '150', 'Seat: 6')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('RUECKENSTRECKER', '34', 'Legs: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('CRUNCH BAUCHBANK', '58', 'Legs: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('RUDERN', '', 'Resistance: 10; >300 J; Repeats in meters')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('OVERHEAD PRESS', '40', 'Seat: 3; Handhold: Outer')");
        // PrehabLab:
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Mobilisation Hüftrotation', '1', 'Block I - Mobilisation; Pause: 20 sec | Start: die Arme sind nach hinten abgestützt; die Wirbelsäule ist gerade | Ausführung: beide Beine im Wechsel nach rechts und links auf der Unterlage ablegen - immer ein Bein auf der Innenseite und das andere Bein auf der Außenseite | Fokus: Becken und Lendenwirbelsäule drehen mit; die Fersen halten Kontakt zur Unterlage')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Stretching Hamstrings', '2', 'Block I - Mobilisation; Pause: 20 sec | Start: den Oberschenkel des zu dehnenden Beins mit Armen am Bauch fixieren | Ausführung: das Knie des angezogenen Beins maximal strecken während der Oberschenkel am Bauch fixiert bleibt | Fokus: das abgelegte Bein der Gegenseite gestreckt auf der Unterlage halten')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Terminal Knee Extension', '3', 'Block II - Aktivierung; Pause: 20 sec | Ausführung: Knie endgradig gegen Widerstand strecken; in der vollen Streckung Oberschenkel anspannen und Kniescheibe hochziehen; Spannung 2 Sekunden halten')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Standing Hip Abduction', '4', 'Block II - Aktivierung; Pause: 20 sec | Ausführung: aus dem Einbeinstand das gestreckte Spielbein nach außen abspreizen | Fokus: die Zehenspitzen zeigen nach vorne; der Oberkörper bleibt aufrecht')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Wall Drill Load & Lift Resisted', '5', 'Block II - Aktivierung; Pause: 20 sec | Ausführung: Kopf, Rumpf und Standbein bilden eine Linie; zwischen Schulterblättern rausdrücken; Gesäss und Bauch anspannen; Spielbein in Verlängerung des Oberkörpers nach hinten strecken, Standbein leicht beugen; Kniehub mit hochgezogenem Fuss, beim Standbein Ferse anheben')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Split Squat', '6', 'Block III - Funktion; Pause: 20 sec | Ausführung: Kniebeuge aus dem Ausfallschritt: das vordere Knie beugen und das hintere Knie unter dem Hüftgelenk zur Unterlage absenken; nach jeder Wiederholung beide Knie wieder vollständig strecken | Fokus: den Oberkörper mit neutraler Wirbelsäule aufrecht halten; das vordere Knie steht in der gebeugten Position über dem Fuß; die vordere Ferse hält Kontakt zur Unterlage')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Hip Thrust unilateral', '7', 'Block III - Funktion; Pause: 20 sec | Start: Auflagefläche Unterrand der Schulterblätter und die Unterarme; ein Bein ist von der Unterlage abgehoben; die Fußspitze des Stützbeins zeigt nach vorne | Ausführung: das Hüftgelenk vollständig strecken - das Becken bewegt sich nach oben; aktive Gesäßspannung am Bewegungsende - Squeeze | Fokus: die Lendenwirbelsäule in einer neutralen Position kontrollieren')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Copenhagen adductor', '8', 'Block III - Funktion; Pause: 20 sec | Start: Ellenbogen steht unter Schulter; oberes Bein liegt einschließlich dem Knie auf der Bank auf; Hüfte ist gestreckt; unteres Bein ist möglichst gestreckt | Ausführung: Gleichzeitiges absenken des unteren Beins und der Hüfte bis Kontakt von Fuß und Boden; Rückkehr in Startposition | Fokus: Kontrolliertes/ langsames Absenken; Rumpfkontrolle')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinpresse einbeinig', '9', 'Block IV - Gym; Pause: 20 sec | Start: Über den Hebel unterhalb des Sitzes die Sitzposition passend einstellen | Ausführung: Kontrolliertes Strecken der Knie. Langsames zurückführen des Gewichts | Hinweise: Diese Übung kann ggf. auch 1 Beinig durchgeführt werden.')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinstrecker einbeinig', '10', 'Block IV - Gym; Pause: 20 sec | Start: Über den Hebel links hinter dem Sitz die passende Sitzposition einstellen | Ausführung: Kontrolliertes Strecken der Knie bis in die volle Streckung. Aktives Bremsen auf dem Rückweg der Bewegung.')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Wall Sit', '3', 'Block II - Aktivierung; Pause: 20 sec; Repeats in Sekunden | Start: der Rücken lehnt an der Wand; die Oberschenkel sind parallel zur Unterlage; Unterschenkel sind senkrecht; die Füße zeigen nach vorne | Ausführung: die Position halten | Fokus: nicht mit den Armen abstützen')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Wall Drill (Triple Extension)', '5', 'Block II - Aktivierung; Pause: 20 sec | Start: Einbeinstand in leichter Schräglage, Hände stützen an einer Wand, Oberkörper und Standbein bilden eine Linie mit voller Knie- und Hüftstreckung, Knie des Spielbeins ist zur Brust gezogen | Ausführung: Im Standbein Ferse heben und senken, dabei Ausgangsstellung verteidigen, Gesäß und Bauch anspannen')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Step Up with Knee Drive', '8', 'Block III - Funktion; Pause: 20 sec | Ausführung: von hinten auf die Box steigen; Knie- und Hüftgelenk des Standbeins vollständig strecken; das Knie des anderen Beines soweit hochziehen wie Becken und Lendenwirbelsäule in einer neutralen Position kontrolliert werden können | Fokus: beim Aufsteigen vor allem über das vordere Bein hochdrücken - wenig Abdrücken über das hintere Bein')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Single Leg Heel Raises', '9', 'Block III - Funktion; Pause: 20 sec | Ausführung: die Ferse über das volle Bewegungsausmaß abheben und absenken; den Vorfuß gleichmäßig belasten: nicht auf den Fuß-Außenrand kippen; Körper senkrecht nach oben - nicht nach vorne schieben; mit den Händen nur für die Balance leicht abstützen')");
        // All-Inclusive-Fitness:
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Fahrrad', '', 'Seat: 7.5; Resistance: 10; >29 km/h; Repeats in minutes')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Cross Walker', '', 'Resistance: 10; >7.2 miles/h; Repeats in minutes')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Klimmzug Breit', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Pushdown am Kabelzug', 'B06', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinbeuger', '5013', 'Knees: 16; Seat: 3; Feet: 5; Legs: 6')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinstrecker', '5013', 'Knees: 9; Seat: 3; Feet: 5; Legs: 6')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinheben an der Stange', '', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Butterfly', '5014', 'Seat: 5; Arms: 2')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Rückenzugmaschine', '3020', 'Seat: 5; Legs: 3')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Schulterpresse Dual', '3043', 'Seat: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Adduktor', '5011', 'Legs: 4')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Abduktor', '5011', 'Legs: 1')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Rückenstrecker', '', 'Legs: 6')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Bizepsmaschine', '3010', 'Seat: 5')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinbeuger Liegend', '3002', 'Feet: 5; Legs: 11')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinpresse Oben', '3030', 'Seat: 6')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Beinpresse Zehen', '3030', 'Seat: 6')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Crunch Matte', '58', '')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Rudern', '', 'Resistance: 10; >200 Watt; Repeats in meters')");
        database.execSQL("INSERT OR IGNORE INTO `exerciseInfo` (`name`, `token`, `remarks`) VALUES('Schrägbank', '3023', 'Seat: 5; Handhold: Inner')");
    }

    private static void insertInitWorkoutUnits(final AppDatabase database)
    {
        final List<ExerciseSetEntity> exerciseSetListA = new ArrayList<>(23);
        exerciseSetListA.add(new ExerciseSetEntity("FAHRRAD", 5, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("CROSS WALKER", 5, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("KLIMMZUG VORNE", 10, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("KLIMMZUG VORNE", 8, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("KLIMMZUG VORNE", 7, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("PUSHDOWN AM KABELZUG", 18, 21.25F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINBEUGER", 19, 30.4F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINSTRECKER", 19, 14.F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINHEBEN AN DER STANGE", 15, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINHEBEN AN DER STANGE", 13, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINHEBEN AN DER STANGE", 11, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("BUTTERFLY", 17, 39.4F));
        exerciseSetListA.add(new ExerciseSetEntity("LATZUG", 18, 42.1F));
        exerciseSetListA.add(new ExerciseSetEntity("SCHULTERPRESSE", 17, 28.1F));
        exerciseSetListA.add(new ExerciseSetEntity("ADDUKTOR", 15, 43.3F));
        exerciseSetListA.add(new ExerciseSetEntity("ABDUKTOR", 15, 43.3F));
        exerciseSetListA.add(new ExerciseSetEntity("BIZEPSMASCHINE", 17, 39.4F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINBEUGER LIEGEND", 16, 38.3F));
        exerciseSetListA.add(new ExerciseSetEntity("BEINPRESSE", 16, 90.F));
        exerciseSetListA.add(new ExerciseSetEntity("RUECKENSTRECKER", 25, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("CRUNCH BAUCHBANK", 36, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("RUDERN", 1000, 0.F));
        exerciseSetListA.add(new ExerciseSetEntity("OVERHEAD PRESS", 19, 31.5F));
        insertInitWorkoutUnit(database, "Body+Souls", "HIT full-body", "High intensity training full-body", exerciseSetListA);
        final List<ExerciseSetEntity> exerciseSetListB = new ArrayList<>(38);
        exerciseSetListB.add(new ExerciseSetEntity("Mobilisation Hüftrotation", 20, 0.F));
        exerciseSetListB.add(new ExerciseSetEntity("Mobilisation Hüftrotation", 20, 0.F));
        exerciseSetListB.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Terminal Knee Extension", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Terminal Knee Extension", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Terminal Knee Extension", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Terminal Knee Extension", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Wall Drill Load & Lift Resisted", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Wall Drill Load & Lift Resisted", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Wall Drill Load & Lift Resisted", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Wall Drill Load & Lift Resisted", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Copenhagen adductor", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Copenhagen adductor", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Copenhagen adductor", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Copenhagen adductor", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.LEFT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.RIGHT));
        exerciseSetListB.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.LEFT));
        insertInitWorkoutUnit(database, "PrehabLab", "TP Knie 1", "Ziel: Funktionsverbesserung UEX; Dauer: 30 Minuten; Frequenz: 3-4x pro Woche", exerciseSetListB);
        final List<ExerciseSetEntity> exerciseSetListC = new ArrayList<>(25);
        exerciseSetListC.add(new ExerciseSetEntity("Fahrrad", 5, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Cross Walker", 5, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Klimmzug Breit", 9, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Klimmzug Breit", 7, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Klimmzug Breit", 5, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Pushdown am Kabelzug", 16, 40.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinbeuger", 15, 60.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinstrecker", 18, 20.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinheben an der Stange", 15, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinheben an der Stange", 13, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinheben an der Stange", 11, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Butterfly", 16, 35.F));
        exerciseSetListC.add(new ExerciseSetEntity("Rückenzugmaschine", 18, 50.F));
        exerciseSetListC.add(new ExerciseSetEntity("Schulterpresse Dual", 18, 30.F));
        exerciseSetListC.add(new ExerciseSetEntity("Adduktor", 17, 50.F));
        exerciseSetListC.add(new ExerciseSetEntity("Abduktor", 20, 50.F));
        exerciseSetListC.add(new ExerciseSetEntity("Rückenstrecker", 25, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Bizepsmaschine", 15, 25.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinbeuger Liegend", 17, 35.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinpresse Oben", 16, 101.F));
        exerciseSetListC.add(new ExerciseSetEntity("Beinpresse Zehen", 17, 93.F));
        exerciseSetListC.add(new ExerciseSetEntity("Crunch Matte", 36, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Rudern", 1000, 0.F));
        exerciseSetListC.add(new ExerciseSetEntity("Schrägbank", 19, 30.F));
        insertInitWorkoutUnit(database, "All-Inclusive-Fitness", "HIT full-body", "High intensity training full-body", exerciseSetListC);
        final List<ExerciseSetEntity> exerciseSetListD = new ArrayList<>(40);
        exerciseSetListD.add(new ExerciseSetEntity("Mobilisation Hüftrotation", 20, 0.F));
        exerciseSetListD.add(new ExerciseSetEntity("Mobilisation Hüftrotation", 20, 0.F));
        exerciseSetListD.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Stretching Hamstrings", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Wall Sit", 60, 0.F));
        exerciseSetListD.add(new ExerciseSetEntity("Wall Sit", 60, 0.F));
        exerciseSetListD.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Standing Hip Abduction", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Wall Drill (Triple Extension)", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Wall Drill (Triple Extension)", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Wall Drill (Triple Extension)", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Wall Drill (Triple Extension)", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Split Squat", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Hip Thrust unilateral", 12, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Step Up with Knee Drive", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Step Up with Knee Drive", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Step Up with Knee Drive", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Step Up with Knee Drive", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Single Leg Heel Raises", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Single Leg Heel Raises", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Single Leg Heel Raises", 10, 0.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Single Leg Heel Raises", 10, 0.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinpresse einbeinig", 10, 29.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.LEFT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.RIGHT));
        exerciseSetListD.add(new ExerciseSetEntity("Beinstrecker einbeinig", 10, 5.F, ExerciseSide.LEFT));
        insertInitWorkoutUnit(database, "PrehabLab", "TP Knie 2", "Ziel: Funktionsverbesserung UEX; Dauer: 30 Minuten; Frequenz: 3-4x pro Woche", exerciseSetListD);
    }

    private static void insertInitWorkoutUnit(final AppDatabase database, String studio, String name, String description, List<ExerciseSetEntity> exerciseSets)
    {
        final WorkoutUnitEntity workoutUnit = new WorkoutUnitEntity(studio, name, description, WorkoutUnitEntity.exerciseSets2exerciseNames(exerciseSets), null);
        workoutUnit.setId(database.workoutUnitDao().insert(workoutUnit));
        for (ExerciseSetEntity exerciseSet : exerciseSets)
        {
            exerciseSet.setWorkoutUnitId(workoutUnit.getId());
        }
        database.exerciseSetDao().insert(exerciseSets);
    }

    private static void insertDefaultPictures(@NonNull SupportSQLiteDatabase database)
    {
        // PrehabLab:
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_01_1.jpg;tp_knie_01_2.jpg;tp_knie_01_3.jpg", "Mobilisation Hüftrotation"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_02_1.jpg;tp_knie_02_2.jpg", "Stretching Hamstrings"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_03_1.jpg;tp_knie_03_2.jpg", "Terminal Knee Extension"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_04_1.jpg;tp_knie_04_2.jpg", "Standing Hip Abduction"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_05_1.jpg;tp_knie_05_2.jpg", "Wall Drill Load & Lift Resisted"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_06_1.jpg;tp_knie_06_2.jpg", "Split Squat"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_07_1.jpg;tp_knie_07_2.jpg", "Hip Thrust unilateral"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_08_1.jpg;tp_knie_08_2.jpg", "Copenhagen adductor"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_09_1.jpg;tp_knie_09_2.jpg", "Beinpresse einbeinig"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_10_1.jpg;tp_knie_10_2.jpg", "Beinstrecker einbeinig"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_11_1.jpg", "Wall Sit"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_12_1.jpg;tp_knie_12_2.jpg", "Wall Drill (Triple Extension)"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_13_1.jpg;tp_knie_13_2.jpg", "Step Up with Knee Drive"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"tp_knie_14_1.jpg;tp_knie_14_2.jpg", "Single Leg Heel Raises"});
        // All-Inclusive-Fitness:
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_fahrrad.jpg", "Fahrrad"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_cross_walker.jpg", "Cross Walker"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_pushdown_am_kabelzug.jpg", "Pushdown am Kabelzug"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_beinbeuger.jpg", "Beinbeuger"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_beinstrecker.jpg", "Beinstrecker"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_butterfly.jpg", "Butterfly"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_rueckenzugmaschine.jpg", "Rückenzugmaschine"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_adduktor_abduktor.jpg", "Adduktor"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_adduktor_abduktor.jpg", "Abduktor"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_rueckenstrecker.jpg", "Rückenstrecker"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_beinbeuger_liegend.jpg", "Beinbeuger Liegend"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_beinpresse.jpg", "Beinpresse Oben"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_beinpresse.jpg", "Beinpresse Zehen"});
        database.execSQL("UPDATE `exerciseInfo` SET `pictures` = ? WHERE `name` = ?", new Object[]{"all_inclusive_schraegbank.jpg", "Schrägbank"});
    }


    // --------------------
    // Functional code
    // --------------------

    private static AppDatabase instance;

    public abstract WorkoutUnitDao workoutUnitDao();
    public abstract ExerciseInfoDao exerciseInfoDao();
    public abstract ExerciseSetDao exerciseSetDao();

    private final MutableLiveData<Boolean> isDatabaseCreated = new MutableLiveData<>();

    /* Build the database. {@link Builder#build()} only sets up the database configuration and creates a new instance of the database.
     * The SQLite database is only created when it's accessed for the first time. */
    private static AppDatabase buildDatabase(final Context context, final AppExecutors executors)
    {
        Callback callback = new Callback()
        {
            @Override
            public void onCreate(@NonNull SupportSQLiteDatabase db)
            {
                super.onCreate(db);
                executors.getDiskIO().execute(() ->
                {
                    // Initialize database:
                    AppDatabase database = AppDatabase.getInstance(context, executors);
                    database.runInTransaction(() ->
                    {
                        // Insert default info data:
                        insertDefaultExerciseInfo(db);
                        insertDefaultPictures(db);
                        // Insert initial workout units:
                        insertInitWorkoutUnits(database);
                    });
                    // Notify that the database was created and is ready to be used:
                    database.setDatabaseCreated();
                });
            }
        };
        return Room.databaseBuilder(context, AppDatabase.class, DATABASE_NAME).addCallback(callback).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build();
    }

    public static AppDatabase getInstance(final Context context, final AppExecutors executors)
    {
        if (instance == null)
        {
            synchronized (AppDatabase.class)
            {
                if (instance == null)
                {
                    instance = buildDatabase(context.getApplicationContext(), executors);
                    instance.updateDatabaseCreated(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    /* Check whether the database already exists and expose it via {@link #getDatabaseCreated()}. */
    private void updateDatabaseCreated(final Context context)
    {
        if (context.getDatabasePath(DATABASE_NAME).exists())
        {
            setDatabaseCreated();
        }
    }

    private void setDatabaseCreated()
    {
        isDatabaseCreated.postValue(true);
    }

    public LiveData<Boolean> getDatabaseCreated()
    {
        return isDatabaseCreated;
    }
}