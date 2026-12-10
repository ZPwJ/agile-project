package io.github.student.agile.issue;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public record Estimation(
        @Column(name = "estimation") int value,
        @Enumerated(EnumType.STRING) @Column(name = "estimation_unit") EstimationUnit unit
) {
    public Estimation {
        if (value < 0) {
            throw new IllegalArgumentException("Estimation value cannot be negative");
        }
        if (unit == null) {
            throw new IllegalArgumentException("Estimation unit is required");
        }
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

    public static Estimation of(int value, EstimationUnit unit) {
        return new Estimation(value, unit);
    }

    public static Estimation zero(EstimationUnit unit) {
        return new Estimation(0, unit);
    }
}