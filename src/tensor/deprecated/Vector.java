package tensor.deprecated;

import tensor.Index;
import tensor.Tensor;
import tensor.TensorConsistencyException;

/**
 * Rank-1 tensor: one {@link Index} and {@code data.length == dim}. Constructors take a single index,
 * not an array (internally stored as a one-element {@code Index[]}).
 *
 * @deprecated Use {@link Tensor#vector(String, double[], Index)} (or
 *     {@link Tensor#vector(String, java.util.ArrayList, Index)}) and {@link Tensor} norms instead.
 */
@Deprecated(forRemoval = true)
public class Vector extends Tensor {

    public Vector(String name, double[] data, Index index, int dim) {
        super(name, data, new Index[] { index }, dim);
        if (dim <= 0) {
            throw new TensorConsistencyException("Vector dimension must be positive");
        }
    }

    /** The sole tensor index for this vector. */
    public Index getIndex() {
        return getIndices()[0];
    }

    /** Number of components ({@code dim} for a valid vector). */
    public int length() {
        return getData().length;
    }

    /** {@code √(Σᵢ xᵢ²)} */
    public double norm2() {
        double sum = 0.0;
        for (double x : getData()) {
            sum += x * x;
        }
        return Math.sqrt(sum);
    }

    /** {@code Σᵢ |xᵢ|} */
    public double norm1() {
        double sum = 0.0;
        for (double x : getData()) {
            sum += Math.abs(x);
        }
        return sum;
    }

    /** {@code maxᵢ |xᵢ|} */
    public double normInf() {
        double m = 0.0;
        for (double x : getData()) {
            m = Math.max(m, Math.abs(x));
        }
        return m;
    }

    @Override
    public String toString() {
        return super.toString().replaceFirst("^Tensor:", "Vector:");
    }
}
