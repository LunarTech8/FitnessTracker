package com.romanbrunner.apps.fitnesstracker.database;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.romanbrunner.apps.fitnesstracker.model.ExerciseSet;
import com.romanbrunner.apps.fitnesstracker.model.ExerciseSide;

import java.util.Date;
import java.util.List;
import java.util.Objects;


@Entity(tableName = "exerciseSets",
        foreignKeys =
        {
            @ForeignKey(entity = WorkoutUnitEntity.class, parentColumns = "id", childColumns = "workoutUnitId", onDelete = ForeignKey.CASCADE),
            @ForeignKey(entity = ExerciseInfoEntity.class, parentColumns = "name", childColumns = "exerciseInfoName", onDelete = ForeignKey.RESTRICT)
        },
        indices =
        {
            @Index(value = "workoutUnitId"),
            @Index(value = "exerciseInfoName")
        })
public class ExerciseSetEntity implements ExerciseSet
{
    // --------------------
    // Functional code
    // --------------------

    @PrimaryKey(autoGenerate = true) private int id;
    private Long workoutUnitId;
    private String exerciseInfoName;
    private int repeats;
    private float weight;
    @NonNull private ExerciseSide side = ExerciseSide.BOTH;
    private boolean done;

    @Override
    public int getId()
    {
        return id;
    }

    @Override
    public Long getWorkoutUnitId()
    {
        return workoutUnitId;
    }

    @Override
    public String getExerciseInfoName()
    {
        return exerciseInfoName;
    }

    @Override
    public int getRepeats()
    {
        return repeats;
    }

    @Override
    public float getWeight()
    {
        return weight;
    }

    @Override
    public @NonNull ExerciseSide getSide()
    {
        return side;
    }

    @Override
    public boolean isDone()
    {
        return done;
    }

    @Override
    public void setId(int id)
    {
        this.id = id;
    }

    @Override
    public void setWorkoutUnitId(Long workoutUnitId)
    {
        this.workoutUnitId = workoutUnitId;
    }

    @Override
    public void setExerciseInfoName(String exerciseInfoName)
    {
        this.exerciseInfoName = exerciseInfoName;
    }

    @Override
    public void setRepeats(int repeats)
    {
        this.repeats = repeats;
    }

    @Override
    public void setWeight(float weight)
    {
        this.weight = weight;
    }

    @Override
    public void setSide(@NonNull ExerciseSide side)
    {
        this.side = side;
    }

    @Override
    public void setDone(boolean done)
    {
        this.done = done;
    }

    ExerciseSetEntity() {}
    @Ignore
    public ExerciseSetEntity(Long workoutUnitId, String exerciseInfoName, int repeats, float weight, @NonNull ExerciseSide side)
    {
        this.workoutUnitId = workoutUnitId;
        this.exerciseInfoName = exerciseInfoName;
        this.repeats = repeats;
        this.weight = weight;
        this.side = side;
        done = false;
    }
    @Ignore
    public ExerciseSetEntity(String exerciseInfoName, int repeats, float weight, @NonNull ExerciseSide side)
    {
        this(null, exerciseInfoName, repeats, weight, side);
    }
    @Ignore
    public ExerciseSetEntity(String exerciseInfoName, int repeats, float weight)
    {
        this(exerciseInfoName, repeats, weight, ExerciseSide.BOTH);
    }
    @Ignore
    public ExerciseSetEntity(ExerciseSet exerciseSet, Long workoutUnitId)
    {
        this(workoutUnitId, exerciseSet.getExerciseInfoName(), exerciseSet.getRepeats(), exerciseSet.getWeight(), exerciseSet.getSide());
    }

    public static boolean isContentTheSame(ExerciseSet exerciseSetA, ExerciseSet exerciseSetB)
    {
        return exerciseSetA.getId() == exerciseSetB.getId()
            && exerciseSetA.isDone() == exerciseSetB.isDone()
            && exerciseSetA.getRepeats() == exerciseSetB.getRepeats()
            && exerciseSetA.getSide() == exerciseSetB.getSide()
            && Float.compare(exerciseSetA.getWeight(), exerciseSetB.getWeight()) == 0
            && Objects.equals(exerciseSetA.getWorkoutUnitId(), exerciseSetB.getWorkoutUnitId())
            && Objects.equals(exerciseSetA.getExerciseInfoName(), exerciseSetB.getExerciseInfoName());
    }
    public static boolean isContentTheSame(List<ExerciseSetEntity> exerciseSetListA, List<ExerciseSetEntity> exerciseSetListB)
    {
        if (exerciseSetListA.size() != exerciseSetListB.size())
        {
            return false;
        }
        for (int i = 0; i < exerciseSetListA.size(); i++)
        {
            if (!isContentTheSame(exerciseSetListA.get(i), exerciseSetListB.get(i)))
            {
                return false;
            }
        }
        return true;
    }
}