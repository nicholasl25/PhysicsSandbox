package tensor;

import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TensorTest {

    // Create list of indices to be used several times
    static Index a1 = new Index('a', true);
    static Index a2 = new Index('a', false);
    static Index b1 = new Index('b', true);
    static Index b2 = new Index('b', false);
    static Index c1 = new Index('c', true);
    static Index c2 = new Index('c', false);

    // Create data arrays to be used several times
    static double[] scalar0 = { 10.0 };

    static double[] data0 = { 1.0, 2.0, 3.0, 4.0 };
    static double[] data1 = { -1.0, 0.0, 0.0, -1.0 };
    static double[] data2 = { 4.0, 0.0, 0.0, 4.0 };

    // Create array of indices to be used several times
    static Index[] scalar_indices = {};

    static Index[] covar_vector_indices1 = {a1};
    static Index[] contra_vector_indices1 = {a2};

    static Index[] matrix_indices0 = {a1, a2};
    static Index[] matrix_indices1 = {b1, c2};
    static Index[] matrix_indices2 = {c1, a2};

    // Rank-0 tensors use dim=0 (dimensionless scalar).
    static Tensor S0 = Tensor.scalar("S", 10.0);
    static Tensor S1 = Tensor.scalar("S", -0.5);

    // Legacy scalar representation retained for constructor/migration behavior checks.
    static Tensor Slegacy = new Tensor("S", scalar0, scalar_indices, 2);

    static Tensor V4d_a = new Tensor("V", data0, covar_vector_indices1, 4);
    static Tensor V4d$a = new Tensor("V", data0, contra_vector_indices1, 4);

    static Tensor V2d_a = Tensor.vector("V", new double[] { 3.14, -0.618 }, a1);

    static Tensor M2d_a$a = new Tensor("T", data0, matrix_indices0, 2);
    static Tensor M2d_b$c = new Tensor("T", data1, matrix_indices1, 2);
    static Tensor M2d_c$a = new Tensor("N", data2, matrix_indices2, 2);

    static Tensor I2d$a_b = new Tensor("I",
            new double[] { 1.0, 0.0, 0.0, 1.0 },
            new Index[] { a2, b1 },
            2);

    static Tensor M2d_c$b = new Tensor("R",
            new double[] { 0.37, -2.14, 9.01, 0.5 },
            new Index[] { c1, b2 },
            2);

    static Tensor M2d_b$a = new Tensor("R",
            new double[] { 6.0, -2.0, 3.0, 1.0 },
            new Index[] { b1, a2 },
            2);

    @Nested
    @DisplayName("Create Tensor")
    class CreateTensorCategory {
        @Test
        void testCreateTensor1() {
            assertEquals(2, M2d_a$a.getDim());
            assertEquals(2, M2d_a$a.rank());
            assertEquals(1.0, M2d_a$a.getData()[0]);
            assertEquals(4.0, M2d_a$a.getData()[3]);
            assertTrue(M2d_a$a.getIndices()[0] == a1);
            assertTrue(M2d_a$a.getIndices()[1] == a2);
        }

        @Test
        void testFactoriesAndAccessors() {
            Tensor s = Tensor.scalar(3.5);
            assertEquals("scalar", s.getName());
            assertEquals(0, s.rank());
            assertEquals(0, s.getDim());
            assertEquals(3.5, s.asScalar());
            assertEquals(3.5, s.at());

            Tensor v = Tensor.vector("v", new double[] { 1.0, 2.0, 3.0 }, a1);
            assertEquals(1, v.rank());
            assertEquals(3, v.getDim());
            assertEquals(2.0, v.at(1));

            Tensor vList = Tensor.vector("v", new ArrayList<>(Arrays.asList(1.0, 2.0, 3.0)), a1);
            assertTrue(v.strictEquals(vList));

            Tensor m = Tensor.matrix("M", new double[][] { { 1.0, 2.0 }, { 3.0, 4.0 } }, a1, a2);
            assertTrue(M2d_a$a.strictEquals(m));
            assertEquals(2.0, m.at(0, 1));
            assertEquals(3.0, m.at(1, 0));
        }

    }

    @Nested
    @DisplayName("Norms and Scaling")
    class NormsAndScalingCategory {
        @Test
        void testNorms() {
            Tensor v = Tensor.vector("u", new double[] { 1.0, -2.0, 3.0, -4.0 }, a1);
            assertEquals(Math.sqrt(30.0), v.norm2(), 1e-12);
            assertEquals(10.0, v.norm1(), 1e-12);
            assertEquals(4.0, v.normInf(), 1e-12);
            assertEquals(Math.sqrt(30.0), M2d_a$a.norm2(), 1e-12);
        }

        @Test
        void testScale() {
            Tensor scaled = V4d_a.scale(10.0);
            Tensor expected = Tensor.vector("V", new double[] { 10.0, 20.0, 30.0, 40.0 }, a1);
            assertTrue(expected.strictEquals(scaled));
            assertEquals(1.0, V4d_a.at(0), "scale() should not mutate original tensor");
        }
    }

    @Nested
    @DisplayName("Tensor Addition and Subtraction")
    class TensorAdditionCategory {
        @Test
        void testCanAdd() {
            assertTrue(S0.canAdd(S1));
            assertTrue(V4d_a.canAdd(Tensor.vector("U", new double[] { 4, 3, 2, 1 }, new Index('a', true))));
            assertTrue(M2d_a$a.canAdd(M2d_a$a.permute(a2, a1)));
            assertFalse(V4d_a.canAdd(V2d_a));
            assertFalse(V4d_a.canAdd(V4d$a));
            assertFalse(M2d_b$c.canAdd(M2d_c$a));
        }

        @Test
        void testAddAndSubtractSameOrderAndScalar() {
            assertEquals(9.5, S0.add(S1).asScalar(), 1e-12);
            assertEquals(10.5, S0.subtract(S1).asScalar(), 1e-12);

            Tensor u = Tensor.vector("U", new double[] { 4, 3, 2, 1 }, a1);
            assertTrue(Tensor.vector("V", new double[] { 5, 5, 5, 5 }, a1).strictEquals(V4d_a.add(u)));
            assertTrue(Tensor.vector("V", new double[] { -3, -1, 1, 3 }, a1).strictEquals(V4d_a.subtract(u)));
        }

        @Test
        void testAddAndSubtractReorderedIndices() {
            Tensor other = Tensor.matrix("B", new double[][] { { 1, 2 }, { 3, 4 } }, a2, a1);
            Tensor expectedSum = Tensor.matrix("T", new double[][] { { 2, 5 }, { 5, 8 } }, a1, a2);
            Tensor expectedDiff = Tensor.matrix("T", new double[][] { { 0, -1 }, { 1, 0 } }, a1, a2);

            assertTrue(expectedSum.strictEquals(M2d_a$a.add(other)));
            assertTrue(expectedDiff.strictEquals(M2d_a$a.subtract(other)));
            assertEquals(2.0, M2d_a$a.at(0, 1), "add/subtract should not mutate original tensor");
        }

        @Test
        void testIncompatibleAddThrows() {
            assertThrows(TensorConsistencyException.class, () -> V4d_a.add(V4d$a));
            assertThrows(TensorConsistencyException.class, () -> V4d_a.subtract(V2d_a));
        }
    }

    @Nested
    @DisplayName("Tensor Permutation")
    class TensorPermutationCategory {
        @Test
        void testMatrixTransposeAndMixedVariance() {
            Tensor transposed = M2d_a$a.permute(a2, a1);
            Tensor expected = new Tensor("T", new double[] { 1.0, 3.0, 2.0, 4.0 }, new Index[] { a2, a1 }, 2);
            assertTrue(expected.strictEquals(transposed));
            assertEquals(2.0, M2d_a$a.at(0, 1), "permute() should not mutate original tensor");
        }

        @Test
        void testRank3CyclicPermutation() {
            double[] raw = { 0, 1, 2, 3, 4, 5, 6, 7 };
            Tensor t = new Tensor("T", raw, new Index[] { a1, b1, c2 }, 2);
            Tensor p = t.permute(b1, c2, a1);
            for (int a = 0; a < 2; a++) {
                for (int b = 0; b < 2; b++) {
                    for (int c = 0; c < 2; c++) {
                        assertEquals(t.at(a, b, c), p.at(b, c, a));
                    }
                }
            }
            assertTrue(t.strictEquals(p.permute(t.getIndices())));
        }

        @Test
        void testScalarAndInvalidPermutations() {
            assertTrue(S0.strictEquals(S0.permute()));
            assertThrows(TensorConsistencyException.class, () -> M2d_a$a.permute(a1));
            assertThrows(TensorConsistencyException.class, () -> M2d_a$a.permute(a1, b2));
            assertThrows(TensorConsistencyException.class, () -> M2d_a$a.permute(a1, a1));
            assertThrows(TensorConsistencyException.class, () -> M2d_a$a.permute(a1, null));
            assertThrows(TensorConsistencyException.class, () -> M2d_a$a.permute((Index[]) null));
        }
    }

    @Nested
    @DisplayName("Tensor Contraction")
    class TensorContractionCategory {
        @Test
        void testTensorContraction1() {
            Tensor C1 = M2d_a$a.contract('a');
            assertEquals(0, C1.rank(), "Trace of matrix should be rank-0");
            assertEquals(0, C1.getDim(), "Contracted rank-0 tensor should normalize to dim=0");
            assertEquals(5.0, C1.asScalar(), "Trace of matrix should be computed correctly");
            assertTrue(Tensor.scalar(5.0).equals(C1));
        }
    }

    @Nested
    @DisplayName("Tensor Multiplication")
    class TensorMultiplicationCategory {
        @Test
        void testScalarScalarMult() {
            Tensor prod = S0.mulTensor(S1);
            assertEquals(0, prod.rank());
            assertEquals(0, prod.getDim(), "dim=0 should remain dimensionless");
            assertEquals(-5.0, prod.asScalar(), "Standard scalar multiplication");
        }

        @Test
        void testVectorScalarMult() {
            Tensor result1 = V4d_a.mulTensor(S0);
            Tensor result2 = S0.mulTensor(V4d_a);
            Tensor expected = Tensor.vector("T", new double[] { 10.0, 20.0, 30.0, 40.0 }, a1);
            assertTrue(expected.strictEquals(result1));
            assertTrue(result1.strictEquals(result2), "Vector-scalar multiplication should be symmetric");
        }

        @Test
        void testScalarLegacyTensorMultAllowed() {
            Tensor result = S0.mulTensor(Slegacy);
            assertEquals(10.0 * 10.0, result.asScalar());
            assertEquals(2, result.getDim(), "dim=0 scalar should adopt non-zero partner dim");
            assertEquals(0, result.rank());
        }

        @Test
        void testInnerProduct() {
            Tensor result1 = V4d_a.mulTensor(V4d$a);
            Tensor result2 = V4d$a.mulTensor(V4d_a);
            Tensor expected = Tensor.scalar("A", 30.0);

            assertTrue(expected.equals(result1), "Inner product should equal dimensionless Scalar");
            assertTrue(expected.equals(result2), "Inner product should equal dimensionless Scalar");
            assertTrue(result1.strictEquals(result2), "Inner product should be strictly symmetric");
            assertEquals(30.0, result1.asScalar());
        }

        @Test
        void testMatrixVecMult() {
            Tensor V2d$b = new Tensor("V",
                    new double[] { 1.0, 2.0 },
                    new Index[] { b2 },
                    2);

            Tensor u1 = I2d$a_b.mulTensor(V2d$b);
            Tensor expect1 = new Tensor("V",
                    new double[] { 1.0, 2.0 },
                    new Index[] { a2 },
                    2);
            assertTrue(u1.strictEquals(expect1), "δ^a_b v^b should yield v^a");

            Tensor u2 = M2d_b$c.mulTensor(V2d$b);
            Tensor expect2 = new Tensor("V",
                    new double[] { -1.0, -2.0 },
                    new Index[] { c2 },
                    2);
            assertTrue(u2.strictEquals(expect2), "(-I)_b^c v^b = -v^c");
        }

        @Test
        void testMatrixMatMult() {
            Tensor MN = M2d_b$c.mulTensor(M2d_c$a);
            Tensor expectGeneralCase = new Tensor("P",
                    new double[] { -4.0, 0.0, 0.0, -4.0 },
                    new Index[] { b1, a2 },
                    2);
            assertTrue(MN.strictEquals(expectGeneralCase),
                    "(-I)_b^c (4I)_c^a should be (-4I)_b^a");

            Tensor MCb = M2d_c$b.mulTensor(M2d_b$a);
            Tensor expectCbBa = new Tensor("S",
                    new double[] { -4.2, -2.88, 55.56, -17.52 },
                    new Index[] { c1, a2 },
                    2);
            assertTrue(MCb.strictEquals(expectCbBa),
                    "M_c^b M_b^a should contract b to yield P[c,a]");
        }
    }

    @Nested
    @DisplayName("Error Cases")
    class ErrorCasesCategory {
        @Test
        void contractWithNoSuchIndex_throws() {
            TensorContractionException ex = assertThrows(TensorContractionException.class,
                    () -> M2d_a$a.contract('z'));
            assertEquals("Less than two indices found with id : z", ex.getMessage());
        }

        @Test
        void contractWithOnlyOneOccurrence_throws() {
            TensorContractionException ex = assertThrows(TensorContractionException.class,
                    () -> V2d_a.contract('a'));
            assertEquals("Less than two indices found with id : a", ex.getMessage());
        }

        @Test
        void mulTensorMismatchedDimensionBothNonZero_throws() {
            TensorDimensionMismatchException ex = assertThrows(TensorDimensionMismatchException.class,
                    () -> V4d_a.mulTensor(M2d_a$a));
            assertEquals("Dimensions of Tensors must match to multiply", ex.getMessage());
        }

        @Test
        void constructorDataLengthMismatch_throws() {
            double[] tooShort = { 1.0, 2.0 };
            TensorConsistencyException ex = assertThrows(TensorConsistencyException.class,
                    () -> new Tensor("Bad", tooShort, matrix_indices0, 2));
            assertEquals("Length of Tensor does not align with dimension and number of indices",
                    ex.getMessage());
        }

        @Test
        void constructorDuplicateSameVarianceIndex_throws() {
            Index[] bad = { a1, new Index('a', true) };
            double[] okSize = { 1.0, 2.0, 3.0, 4.0 };
            TensorConsistencyException ex = assertThrows(TensorConsistencyException.class,
                    () -> new Tensor("Bad", okSize, bad, 2));
            assertEquals("Duplicate co/contravariant index", ex.getMessage());
        }

        @Test
        void factoryAndAccessorErrors_throw() {
            assertThrows(TensorConsistencyException.class, () -> Tensor.vector("w", new double[] {}, a1));
            assertThrows(TensorConsistencyException.class, () -> Tensor.vector("w", new ArrayList<Double>(), a1));
            assertThrows(TensorConsistencyException.class, () -> Tensor.matrix("M", new double[][] {}, a1, b1));
            assertThrows(TensorConsistencyException.class,
                    () -> Tensor.matrix("M", new double[][] { { 1.0, 2.0 } }, a1, b1));
            assertThrows(TensorConsistencyException.class, () -> V2d_a.asScalar());
            assertThrows(TensorConsistencyException.class, () -> M2d_a$a.at(0));
            assertThrows(IndexOutOfBoundsException.class, () -> V2d_a.at(2));
        }
    }
}
