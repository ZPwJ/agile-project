package io.github.student.agile.issue;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public final class Estimation implements Serializable {

    @Column(name = "estimation")
    private int value;

    @Enumerated(EnumType.STRING)
    @Column(name = "estimation_unit")
    private EstimationUnit unit;

    protected Estimation() {
        // Required by JPA / Hibernate Envers
    }

    @JsonCreator
    public Estimation(
            @JsonProperty("value") Integer value,
            @JsonProperty("unit") EstimationUnit unit
    ) {
        if (value == null) {
            throw new IllegalArgumentException("Estimation value is required");
        }
        if (value < 0) {
            throw new IllegalArgumentException("Estimation value cannot be negative");
        }
        if (unit == null) {
            throw new IllegalArgumentException("Estimation unit is required");
        }
        this.value = value;
        this.unit = unit;
    }

    @JsonProperty("value")
    public int value() {
        return value;
    }

    @JsonProperty("unit")
    public EstimationUnit unit() {
        return unit;
    }

    public Estimation plus(Estimation other) {
        if (other == null) {
            throw new IllegalArgumentException("Cannot add null estimation");
        }
        if (this.unit != other.unit) {
            throw new IllegalArgumentException(
                    "Cannot add estimations with different units: " + this.unit + " and " + other.unit
            );
        }
        return new Estimation(this.value + other.value, this.unit);
    }

    public static Estimation of(Integer value, EstimationUnit unit) {
        return new Estimation(value, unit);
    }

    public static Estimation zero(EstimationUnit unit) {
        return new Estimation(0, unit);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Estimation that)) return false;
        return value == that.value && unit == that.unit;
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, unit);
    }

    @Override
    public String toString() {
        return "Estimation[value=" + value + ", unit=" + unit + ']';
    }
}