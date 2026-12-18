package tensor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Set;

/**
 * Dense tensor of any rank stored as a flat {@code data} array: slot {@code indices[0]} is
 * slowest-varying (see {@link #contract(char)} / {@link #mulTensor(Tensor)}). {@code dim} is the
 * size per index; rank-0 scalars use {@code dim == 0} (see {@link #scalar(double)},
 * {@link #vector(String, double[], Index)}, {@link #matrix(String, double[][], Index, Index)}).
 */
public class Tensor {

    private String name;
    private final Index[] indices;
    private final double[] data;
    private final int dim;

    /** Validates {@code data.length == dim^rank} and no duplicate same-type index letters. */
    public Tensor(String name, double[] data, Index[] indices, int dim) {
        this.data = data.clone();
        this.indices = indices.clone();
        this.dim = dim;
        this.name = name;

        checkConsistent();
    }

    public static Tensor scalar(String name, double value) {
        return new Tensor(name, new double[] { value }, new Index[0], 0);
    }

    public static Tensor scalar(double value) {
        return scalar("scalar", value);
    }

    public static Tensor vector(String name, ArrayList<Double> data, Index index) {
        if (data == null || data.isEmpty()) {
            throw new TensorConsistencyException("Vector dimension must be positive");
        }
        double[] components = new double[data.size()];
        for (int i = 0; i < data.size(); i++) {
            components[i] = data.get(i);
        }
        return new Tensor(name, components, new Index[] { index }, components.length);
    }

    public static Tensor vector(String name, double[] components, Index index) {
        if (components == null || components.length == 0) {
            throw new TensorConsistencyException("Vector dimension must be positive");
        }
        return new Tensor(name, components, new Index[] { index }, components.length);
    }

    public static Tensor matrix(String name, double[][] entries, Index rowIndex, Index colIndex) {
        if (entries == null || entries.length == 0) {
            throw new TensorConsistencyException("Matrix dimension must be positive");
        }
        int dim = entries.length;
        double[] data = new double[dim * dim];
        int k = 0;
        for (double[] row : entries) {
            if (row == null || row.length != dim) {
                throw new TensorConsistencyException("Matrix must be square");
            }
            for (double x : row) {
                data[k++] = x;
            }
        }
        return new Tensor(name, data, new Index[] { rowIndex, colIndex }, dim);
    }

    public String getName() {
        return this.name;
    }

    public int rank() {
        return this.indices.length;
    }

    public Index[] getIndices() {
        return this.indices.clone();
    }

    public int getDim() {
        return this.dim;
    }

    /** Defensive copy; mutating the result does not change this tensor. */
    public double[] getData() {
        return this.data.clone();
    }

    /** Package/subclass hook for rare in-place updates (e.g. deprecated {@code Scalar#setValue}). */
    protected void setDataElement(int index, double value) {
        this.data[index] = value;
    }

    /** Returns the single component of a rank-0 tensor. */
    public double asScalar() {
        if (this.indices.length != 0) {
            throw new TensorConsistencyException("Tensor is not a scalar (rank " + this.indices.length + ")");
        }
        return this.data[0];
    }

    /** Returns the component at the given multi-index (one coordinate per index slot). */
    public double at(int... coords) {
        if (coords.length != this.indices.length) {
            throw new TensorConsistencyException(
                    String.format("Expected %d indices, got %d", this.indices.length, coords.length));
        }
        int flat = 0;
        for (int c : coords) {
            if (c < 0 || c >= this.dim) {
                throw new IndexOutOfBoundsException(
                        String.format("Index %d out of bounds for dim %d", c, this.dim));
            }
            flat = flat * this.dim + c;
        }
        return this.data[flat];
    }

    /** Returns a new tensor with every component multiplied by {@code factor}. */
    public Tensor scale(double factor) {
        double[] scaled = new double[this.data.length];
        for (int i = 0; i < this.data.length; i++) {
            scaled[i] = this.data[i] * factor;
        }
        return new Tensor(this.name, scaled, this.indices.clone(), this.dim);
    }

    public boolean canAdd(Tensor other) {
        if (this.dim != other.dim) {
            return false;
        }
        else{
            Set<Index> set1 = Set.of(this.indices);
            Set<Index> set2 = Set.of(other.indices);
            return set1.equals(set2);
        }
    }

    public Tensor add(Tensor other) {
        if (this.canAdd(other)) {
            if (!Arrays.equals(this.indices, other.indices)) {
                other = other.permute(this.indices);
            }

            double[] newData = new double[this.data.length];
            for (int i = 0; i < this.data.length; i++) {
                newData[i] = this.data[i] + other.data[i];
            }
            return new Tensor(this.name, newData, this.indices.clone(), this.dim);
        }
        else {
            throw new TensorConsistencyException("Tensors must have matching dimension and indices to add");
        }
    }

    public Tensor subtract(Tensor other) {
        return this.add(other.scale(-1));
    }

    /**
     * Returns a new tensor with its index slots reordered to {@code targetOrder}, rearranging
     * components so the value at every index assignment is preserved.
     */
    public Tensor permute(Index... targetOrder) {
        int rank = this.indices.length;
        if (targetOrder == null || targetOrder.length != rank) {
            throw new TensorConsistencyException("Permutation must contain the exact same indices as the tensor");
        }

        int[] oldSlotForNew = new int[rank];
        boolean[] used = new boolean[rank];
        for (int newSlot = 0; newSlot < rank; newSlot++) {
            int matchingSlot = -1;
            for (int oldSlot = 0; oldSlot < rank; oldSlot++) {
                if (!used[oldSlot] && this.indices[oldSlot].equals(targetOrder[newSlot])) {
                    matchingSlot = oldSlot;
                    break;
                }
            }
            if (matchingSlot == -1) {
                throw new TensorConsistencyException("Permutation must contain the exact same indices as the tensor");
            }
            used[matchingSlot] = true;
            oldSlotForNew[newSlot] = matchingSlot;
        }

        double[] reorderedData = new double[this.data.length];
        for (int oldFlatIndex = 0; oldFlatIndex < this.data.length; oldFlatIndex++) {
            int[] oldCoords = getIndicesVal(oldFlatIndex);
            int newFlatIndex = 0;
            for (int newSlot = 0; newSlot < rank; newSlot++) {
                newFlatIndex = newFlatIndex * this.dim + oldCoords[oldSlotForNew[newSlot]];
            }
            reorderedData[newFlatIndex] = this.data[oldFlatIndex];
        }

        return new Tensor(this.name, reorderedData, targetOrder, this.dim);
    }

    /** {@code √(Σ x²)} across all components (Euclidean/Frobenius norm). */
    public double norm2() {
        double sum = 0.0;
        for (double x : this.data) {
            sum += x * x;
        }
        return Math.sqrt(sum);
    }

    /** {@code Σ |x|} across all components. */
    public double norm1() {
        double sum = 0.0;
        for (double x : this.data) {
            sum += Math.abs(x);
        }
        return sum;
    }

    /** {@code max |x|} across all components. */
    public double normInf() {
        double m = 0.0;
        for (double x : this.data) {
            m = Math.max(m, Math.abs(x));
        }
        return m;
    }

    /**
     * Tensor product: outer product on components, then Einstein sum over every covariant/contravariant
     * index pair that shares the same letter.
     */
    public Tensor mulTensor(Tensor other){
        if (this.dim != other.dim && this.dim != 0 && other.dim != 0) {
            throw new TensorDimensionMismatchException("Dimensions of Tensors must match to multiply");
        }
        int baseDim = (this.dim != 0) ? this.dim : other.dim;
        int total_idx = this.indices.length + other.indices.length;

        Index[] new_indices = new Index[total_idx];

        /* Created list of combined indices : duplicates removed later with contract()  */
        System.arraycopy(this.indices, 0, new_indices, 0, this.indices.length);
        System.arraycopy(other.indices, 0, new_indices,  this.indices.length, other.indices.length);

        /* Outer product: combined storage uses the same "big-endian" layout as contract():
         * flat = leftDigit0·dim^(na+nb-1) + … + rightDigit(nb-1)·dim^0,
         * i.e. left tensor's index list is the slower (more significant) block, then the right
         * tensor's components vary fastest. That is flatCombined = flatLeft·dim^nb + flatRight. */
        int numLeftSlots = this.indices.length;
        int numRightSlots = other.indices.length;
        int strideRightBlock = (int) Math.pow(baseDim, numRightSlots);
        int outerLinearSize = (int) Math.pow(baseDim, numLeftSlots + numRightSlots);
        double[] outer_prod = new double[outerLinearSize];
        for (int flatCombined = 0; flatCombined < outerLinearSize; flatCombined++) {
            int flatLeft = flatCombined / strideRightBlock;
            int flatRight = flatCombined % strideRightBlock;
            outer_prod[flatCombined] = this.data[flatLeft] * other.data[flatRight];
        }

        Tensor outer_prod_tensor = new Tensor("X", outer_prod, new_indices, baseDim);

        /* Check for duplicate co/contravariant pairs of indices */
        ArrayList<Character> contracted_indices = new ArrayList<>();
        for (int i = 0; i < new_indices.length; i++){
            for (int j = 0; j < i; j++) {
                if (new_indices[i].index() == new_indices[j].index()) {
                    if (new_indices[i].covariant() ^ new_indices[j].covariant()) {
                        contracted_indices.add(new_indices[i].index());
                    }
                    else if (new_indices[i].covariant()) {
                        String idx = Character.toString(new_indices[i].index());
                        String s = String.format("Error concatenating index %s in tensor multiplication: duplicated covariant index", idx);
                        throw new TensorConsistencyException(s);
                    }
                    else {
                        String idx = Character.toString(new_indices[i].index());
                        String s = String.format("Error concatenating index %s in tensor multiplication: duplicated contravariant index", idx);
                        throw new TensorConsistencyException(s);
                    }
                }

            }
        }

        /* Contract over all duplicated indices */
        Tensor intermediate = outer_prod_tensor;
        for (int k = 0; k < contracted_indices.size(); k++) {
            char idx = contracted_indices.get(k);
            intermediate = intermediate.contract(idx);
        }

        return intermediate;

    }

    /** Sums over one repeated index letter (exactly two slots with that letter); removes both slots from the result. */
    public Tensor contract(char idx) {
        /* Find position of two summation indices */
        int idxPos1 = -1;
        int idxPos2 = -1;
        boolean second = false;
        for (int i = 0; i < this.indices.length; i++) {
            if (idx == this.indices[i].index()) {
                if (second) {
                    idxPos2 = i;
                }
                else {
                    idxPos1 = i;
                    second = true;
                }
            }
        }

        if (idxPos1 == -1 || idxPos2 == -1) {
            throw new TensorContractionException(String.format("Less than two indices found with id : %s", idx));
        }
        if (idxPos1 == idxPos2) {
            throw new TensorContractionException("Contracted indices can not be in the same position");
        }
        int length = this.data.length / (this.dim * this.dim);
        double[] new_data = new double[length];

        /* Sum over repeated indices : Einstein Summation Convention.
         * Linear index i encodes multi-indices with indices[0] the slowest-varying slot:
         * digitAtSlot = (i / dim^(n-1-pos)) % dim. */
        int numSlots = this.indices.length;
        for (int i = 0; i < this.data.length; i++) {
            int summationDigitAtPos1 = (i / (int) Math.pow(this.dim, numSlots - 1 - idxPos1)) % this.dim;
            int summationDigitAtPos2 = (i / (int) Math.pow(this.dim, numSlots - 1 - idxPos2)) % this.dim;
            if (summationDigitAtPos1 == summationDigitAtPos2) {
                int new_idx = newIdx(i, idxPos1, idxPos2);
                new_data[new_idx] += this.data[i];
            }
        }

        /* New indices after contraction */
        Index[] new_indices = new Index[this.indices.length - 2];
        int newIdx = 0;
        for (int i = 0; i < this.indices.length; i++) {
            if (i != idxPos1 && i != idxPos2) {
                new_indices[newIdx++] = this.indices[i];
            }
        }

        int outDim = (new_indices.length == 0) ? 0 : this.dim;
        Tensor Contracted = new Tensor(this.name, new_data, new_indices, outDim);
        return Contracted;
    }


    /** Per-slot digits for linear index {@code idx}, matching contract(): slot 0 = indices[0] is slowest. */
    public int[] getIndicesVal(int idx) {
        int numSlots = this.indices.length;
        int[] digitAtSlot = new int[numSlots];
        for (int slot = 0; slot < numSlots; slot++) {
            int powerFromRight = numSlots - 1 - slot;
            digitAtSlot[slot] = (idx / (int) Math.pow(this.dim, powerFromRight)) % this.dim;
        }
        return digitAtSlot;
    }

    /** Linear index in the contracted tensor (same big-endian rule on the surviving slots, in order). */
    public int newIdx(int idx, int idx1, int idx2) {
        int[] digitAtSlot = getIndicesVal(idx);
        int numSlots = this.indices.length;
        int outRank = numSlots - 2;
        int contractedLinearIndex = 0;
        int outSlot = 0;
        for (int slot = 0; slot < numSlots; slot++) {
            if (slot == idx1 || slot == idx2) {
                continue;
            }
            int weightPower = outRank - 1 - outSlot;
            contractedLinearIndex += digitAtSlot[slot] * (int) Math.pow(this.dim, weightPower);
            outSlot++;
        }
        return contractedLinearIndex;
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Tensor: ");
        sb.append(this.name);
        for (int i = 0; i < this.indices.length; i++) {
            
            if (this.indices[i].covariant()) {
                sb.append("_");
            }
            else {
                sb.append("^");
            }
            
            sb.append(this.indices[i].index());
        }

        sb.append("\n[");
        for (int i = 0; i < this.data.length; i++) {
            sb.append(this.data[i]);
            if (i < this.data.length - 1) {
                sb.append(", ");
            }
        }
        sb.append("]");

        return sb.toString();
    }

    // Checks equality of data only
    @Override 
    public boolean equals(Object obj) {
        if (!(obj instanceof Tensor)) {
            return false;
        }

        Tensor T = (Tensor) obj;
        double[] other_data = T.getData();
        double[] this_data = this.data;

        if (this.getDim() != T.getDim()) {
            return false;
        }

        if (this_data.length != other_data.length) {
            return false;
        }

        for (int i = 0; i < other_data.length; i++) {
            if (this_data[i] != other_data[i]) {
                return false;
            }
        }

        return true;
    }

    // Checks equality of data up to some tolerance
    public boolean equalsWithTolerance(Tensor T, double tolerance) {
        double[] other_data = T.getData();
        double[] this_data = this.data;

        if (this_data.length != other_data.length) {
            return false;
        }

        for (int i = 0; i < other_data.length; i++) {
            if (Math.abs(this_data[i] - other_data[i]) > tolerance) {
                return false;
            }
        }

        return true;
    }

    // Checks equality of indices and data
    public boolean strictEquals(Tensor T) {
        if (!this.equals(T)) {
            return false;
        }
        Index[] idx1 = this.getIndices();
        Index[] idx2 = T.getIndices();
        if (idx1.length != idx2.length) {
            return false;
        }

        for (int i = 0; i < idx1.length; i++) {
            if (!idx1[i].equals(idx2[i])) {
                return false;
            }
        }
        return true;
    }

    public void checkConsistent() {
        if (this.data.length != Math.pow(this.dim, this.indices.length)) {
            throw new TensorConsistencyException("Length of Tensor does not align with dimension and number of indices");
        }

        for (int i = 0; i < this.indices.length; i++) {
            for (int j = 0; j < i; j++) {
                Index idx1 = this.indices[i];
                Index idx2 = this.indices[j];
                boolean invalid = (idx1.index() == idx2.index()) && (idx1.covariant() == idx2.covariant());
                if (invalid) {
                    throw new TensorConsistencyException("Duplicate co/contravariant index");
                }
            }
        }
    }

    public void setName(String name) {
        this.name = name;
    }
}
