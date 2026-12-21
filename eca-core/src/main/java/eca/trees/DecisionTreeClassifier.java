package eca.trees;

import eca.core.Assert;
import eca.core.FilterHandler;
import eca.core.InstancesHandler;
import eca.core.ListOptionsHandler;
import eca.core.PermutationsSearcher;
import eca.core.RandomAttributesEnumeration;
import eca.filter.MissingValuesFilter;
import eca.generators.NumberGenerator;
import eca.trees.rules.AbstractRule;
import eca.trees.rules.BinaryRule;
import eca.trees.rules.NominalRule;
import eca.trees.rules.NumericRule;
import weka.classifiers.AbstractClassifier;
import weka.core.Attribute;
import weka.core.Instance;
import weka.core.Instances;
import weka.core.Randomizable;
import weka.core.Utils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Random;

/**
 * Abstract class for generating decision tree model. <p>
 * <p>
 * Valid options are: <p>
 * <p>
 * Set minimum number of instances per leaf. (Default: 2) <p>
 * <p>
 * Set maximum tree depth. (Default: 0 (denotes infinity)) <p>
 * <p>
 * Use random tree. (Default: <tt>false</tt>) <p>
 * <p>
 * Set the number of random attributes at each split. (Default: 0 (denotes all attributes)) <p>
 * <p>
 * Use binary splits. (Default: <tt>true</tt>) <p>
 * <p>
 * Use random splits of each attribute (Default: <tt>false</tt>) <p>
 * <p>
 * Set the number of attribute random splits (Default: 1) <p>
 *
 * @author Roman Batygin
 */
public abstract class DecisionTreeClassifier extends AbstractClassifier
        implements InstancesHandler, ListOptionsHandler, Randomizable, FilterHandler {

    public static final int MIN_RANDOM_SPLITS = 1;

    /**
     * Initial training set
     **/
    private Instances data;

    /**
     * Filtered data
     */
    private Instances filteredData;

    /**
     * Tree root
     **/
    protected TreeNode root;

    /**
     * Number of tree nodes
     **/
    private int numNodes;

    /**
     * Number of tree leaves
     **/
    private int numLeaves;

    /**
     * Number of instances per leaf
     **/
    private int minObj = 2;

    /**
     * Maximum tree depth
     **/
    private int maxDepth;

    /**
     * Number of random attributes at each split
     **/
    private int numRandomAttr;

    /**
     * Random tree?
     **/
    private boolean isRandom;

    /**
     * Use binary splits?
     **/
    private boolean useBinarySplits;

    /**
     * Use random splits?
     */
    private boolean useRandomSplits;

    /**
     * Number of random splits of each attribute
     */
    private int numRandomSplits = 1;

    /**
     * Seed value for random generator
     */
    private int seed;

    /**
     * Tree depth
     **/
    private int depth;

    /**
     * Node split algorithm
     **/
    protected SplitAlgorithm splitAlgorithm;

    protected double[] probabilities;
    protected double[][] probabilitiesMatrix;
    protected int[] childrenSizes;

    protected Random random;

    private final MissingValuesFilter filter = new MissingValuesFilter();

    /**
     * Cached class values for all training instances
     */
    private transient int[] classValues;

    /**
     * Reusable buffers for sorting numeric attributes without object allocations
     */
    private transient int[] sortIndicesBuffer;
    private transient double[] sortValuesBuffer;

    /**
     * Returns the value of random tree.
     *
     * @return the value of random tree
     */
    public final boolean isRandomTree() {
        return isRandom;
    }

    /**
     * Sets the value of random tree.
     *
     * @param isRandom the value of random tree
     */
    public final void setRandomTree(boolean isRandom) {
        this.isRandom = isRandom;
    }

    /**
     * Sets the value of minimum objects per leaf.
     *
     * @param minObj the value of minimum objects per leaf
     * @throws IllegalArgumentException if the value of minimum objects per leaf is less than zero
     */
    public final void setMinObj(int minObj) {
        Assert.notNegative(minObj, "Negative value for min obj. per leaf!");
        this.minObj = minObj;
    }

    /**
     * Returns the value of minimum objects per leaf.
     *
     * @return the value of minimum objects per leaf
     */
    public final int getMinObj() {
        return minObj;
    }

    /**
     * Returns the value of maximum tree depth.
     *
     * @return the value of maximum tree depth
     */
    public final int getMaxDepth() {
        return maxDepth;
    }

    /**
     * Sets the value of maximum tree depth.
     *
     * @param maxDepth the value of maximum tree depth.
     * @throws IllegalArgumentException if the value of maximum tree depth is less than zero
     */
    public void setMaxDepth(int maxDepth) {
        Assert.notNegative(maxDepth, "Negative value for max depth!");
        this.maxDepth = maxDepth;
    }

    /**
     * Returns leaves number.
     *
     * @return leaves number
     */
    public final int numLeaves() {
        return numLeaves;
    }

    /**
     * Returns nodes number
     *
     * @return nodes number
     */
    public final int numNodes() {
        return numNodes;
    }

    /**
     * Returns tree depth.
     *
     * @return tree depth
     */
    public final int depth() {
        return depth;
    }

    /**
     * Returns the value of random attributes number.
     *
     * @return the value of random attributes number
     */
    public final int getNumRandomAttr() {
        return numRandomAttr;
    }

    /**
     * Sets the value of binary splits.
     *
     * @param flag the value of binary splits
     */
    public void setUseBinarySplits(boolean flag) {
        this.useBinarySplits = flag;
    }

    /**
     * Returns the value of binary splits.
     *
     * @return the value of binary splits
     */
    public boolean getUseBinarySplits() {
        return useBinarySplits;
    }

    /**
     * Returns the value of random splits.
     *
     * @return the value of random splits
     */
    public boolean isUseRandomSplits() {
        return useRandomSplits;
    }

    /**
     * Sets the value of random splits.
     *
     * @param useRandomSplits the value of random splits
     */
    public void setUseRandomSplits(boolean useRandomSplits) {
        this.useRandomSplits = useRandomSplits;
    }

    /**
     * Returns the number of random splits of each attribute.
     *
     * @return the number of random splits of each attribute
     */
    public int getNumRandomSplits() {
        return numRandomSplits;
    }

    /**
     * Sets the number of random splits of each attribute.
     *
     * @param numRandomSplits the number of random splits of each attribute
     * @throws IllegalArgumentException if the value the number of random splits is less than {@value MIN_RANDOM_SPLITS}
     */
    public void setNumRandomSplits(int numRandomSplits) {
        if (numRandomSplits < MIN_RANDOM_SPLITS) {
            throw new IllegalArgumentException(
                    String.format(DecisionTreeDictionary.BAD_RANDOM_ATTRS_NUMBER_ERROR_TEXT, MIN_RANDOM_SPLITS));
        }
        this.numRandomSplits = numRandomSplits;
    }

    /**
     * Sets the value of random attributes number
     *
     * @param numRandomAttr the value of random attributes number
     * @throws IllegalArgumentException if the value of random attributes number is less than zero
     */
    public final void setNumRandomAttr(int numRandomAttr) {
        Assert.notNegative(numRandomAttr, "Negative value for num. random attributes!");
        this.numRandomAttr = numRandomAttr;
    }

    @Override
    public int getSeed() {
        return seed;
    }

    @Override
    public void setSeed(int seed) {
        this.seed = seed;
    }

    @Override
    public Instances getData() {
        return data;
    }

    @Override
    public MissingValuesFilter getFilter() {
        return filter;
    }

    @Override
    public double[] distributionForInstance(Instance obj) {
        Instance o = filter.filterInstance(obj);
        TreeNode x = root;
        while (!x.isLeaf()) {
            x = x.getChild(o);
        }
        return Arrays.copyOf(x.getClassProbabilities(), x.getClassProbabilities().length);
    }

    @Override
    public String[] getOptions() {
        List<String> options = getListOptions();
        return options.toArray(new String[options.size()]);
    }

    @Override
    public List<String> getListOptions() {
        List<String> options = new ArrayList<>();
        options.add(DecisionTreeDictionary.MIN_NUM_OBJECTS_IN_LEAF);
        options.add(String.valueOf(minObj));
        options.add(DecisionTreeDictionary.MAX_DEPTH);
        options.add(String.valueOf(maxDepth));
        options.add(DecisionTreeDictionary.RANDOM_TREE);
        options.add(String.valueOf(isRandom));

        if (isRandomTree()) {
            options.add(DecisionTreeDictionary.NUM_RANDOM_ATTRS);
            options.add(String.valueOf(numRandomAttr));
        }

        options.add(DecisionTreeDictionary.BINARY_TREE);
        options.add(String.valueOf(getUseBinarySplits()));
        options.add(DecisionTreeDictionary.RANDOM_SPLITS);
        options.add(String.valueOf(isUseRandomSplits()));

        if (isUseRandomSplits()) {
            options.add(DecisionTreeDictionary.NUM_RANDOM_SPLITS);
            options.add(String.valueOf(numRandomSplits));
        }
        options.add(DecisionTreeDictionary.SEED);
        options.add(String.valueOf(seed));

        return options;
    }

    @Override
    public double classifyInstance(Instance obj) {
        Instance o = filter.filterInstance(obj);
        TreeNode x = root;
        while (!x.isLeaf()) {
            x = x.getChild(o);
        }
        return x.classValue();
    }

    @Override
    public void buildClassifier(Instances data) throws Exception {
        this.data = data;
        if (isRandomTree() && getNumRandomAttr() > data.numAttributes() - 1) {
            setNumRandomAttr(0);
        }
        if (isUseRandomSplits()) {
            setUseBinarySplits(true);
        }
        probabilities = new double[data.numClasses()];
        random = new Random(seed);
        filteredData = filter.filterInstances(data);
        int numInstances = filteredData.numInstances();
        classValues = new int[numInstances];
        for (int i = 0; i < numInstances; i++) {
            classValues[i] = (int) filteredData.instance(i).classValue();
        }
        sortIndicesBuffer = new int[numInstances];
        sortValuesBuffer = new double[numInstances];
        createRoot();
        createDecisionTree(root);
        clearTempData();
    }
    private void createRoot() {
        root = new TreeNode(filteredData);
        root.setDepth(1);
        root.setClassValue(classValue(root));
        double nodeError = calculateNodeError(root);
        root.setNodeError(nodeError);
        root.setNodeSize(root.objectsNum());
        numNodes++;
    }
    private void clearTempData() {
        //Clear if filter is not disabled. If filter is disabled then filteredData = data,
        //and we do not to clear initial data set
        if (!filter.isDisabled()) {
            filteredData.clear();
        }
        classValues = null;
        sortIndicesBuffer = null;
        sortValuesBuffer = null;
    }
    /**
     * Tree node model.
     */
    protected static class TreeNode implements Serializable {
        // For backward compatibility old models
        List<Integer> objects;
        TreeNode[] child;
        TreeNode parent;
        boolean leaf;
        double classValue;
        AbstractRule rule;
        int depth;
        int index;
        double nodeError;
        int nodeSize;
        double[] classProbabilities;

        private static final int[] EMPTY_OBJECTS = new int[0];
        transient int[] fastObjects;
        transient int objectsCount;

        TreeNode(Instances data) {
            int numInstances = data.numInstances();
            this.fastObjects = new int[numInstances];
            for (int i = 0; i < numInstances; i++) {
                this.fastObjects[i] = i;
            }
            this.objectsCount = numInstances;
        }
        TreeNode(TreeNode parent) {
            this.parent = parent;
            this.fastObjects = new int[16];
            this.objectsCount = 0;
        }

        TreeNode getChild(Instance obj) {
            return child[rule.getChild(obj)];
        }

        AbstractRule getRule() {
            return rule;
        }

        TreeNode getChild(int i) {
            return child[i];
        }

        TreeNode lastChild() {
            return getChild(childrenNum() - 1);
        }

        double classValue() {
            return classValue;
        }

        void setClassValue(double classValue) {
            this.classValue = classValue;
        }

        double getNodeError() {
            return nodeError;
        }

        void setNodeError(double nodeError) {
            this.nodeError = nodeError;
        }

        int getNodeSize() {
            return nodeSize;
        }

        void setNodeSize(int nodeSize) {
            this.nodeSize = nodeSize;
        }

        public double[] getClassProbabilities() {
            return classProbabilities;
        }

        public void setClassProbabilities(double[] classProbabilities) {
            this.classProbabilities = classProbabilities;
        }

        int getDepth() {
            return depth;
        }

        void setDepth(int depth) {
            this.depth = depth;
        }

        int index() {
            return index;
        }

        void setIndex(int index) {
            this.index = index;
        }

        void setChild(int i, TreeNode x) {
            child[i] = x;
        }

        int childrenNum() {
            return child.length;
        }

        boolean isLeaf() {
            return leaf;
        }

        void addObject(int objIndex) {
            if (objectsCount == fastObjects.length) {
                fastObjects = Arrays.copyOf(fastObjects, fastObjects.length * 2);
            }
            fastObjects[objectsCount++] = objIndex;
        }

        void clearObjects() {
            fastObjects = EMPTY_OBJECTS;
            objectsCount = 0;
        }

        int objectsNum() {
            return objectsCount;
        }

        int[] objects() {
            return fastObjects;
        }

        TreeNode[] children() {
            return child;
        }

        void setLeaf() {
            leaf = true;
            child = null;
            rule = null;
        }

        boolean isSplit(int bound) {
            for (TreeNode c : child) {
                if (c.objectsNum() < bound) {
                    return false;
                }
            }
            return true;
        }

        boolean isMinObj(int minObj) {
            return objectsNum() <= minObj;
        }

        boolean isMaxDepth(int maxDepth) {
            return depth == maxDepth;
        }

    } //End of class TreeNode

    /**
     * Class for storage node split results.
     */
    protected static class SplitDescriptor {

        TreeNode node;

        AbstractRule rule;

        double currentMeasure;

        SplitDescriptor(TreeNode node, double currentMeasure) {
            this.node = node;
            this.currentMeasure = currentMeasure;
        }

        TreeNode getNode() {
            return node;
        }

        void setRule(AbstractRule rule) {
            this.rule = rule;
        }

        double getCurrentMeasure() {
            return currentMeasure;
        }

        void setCurrentMeasure(double currentMeasure) {
            this.currentMeasure = currentMeasure;
        }

        void setParams(double currentMeasure, AbstractRule rule) {
            setCurrentMeasure(currentMeasure);
            setRule(rule);
        }
    }

    /**
     * Split algorithm interface.
     */
    protected interface SplitAlgorithm extends Serializable {

        double getMeasure(TreeNode x);

        double getMaxMeasure();

        boolean isBetterSplit(double currentMeasure, double measure);

        default void preProcess(TreeNode x) {
        }
    }

    private int getNumChildren(Attribute attribute) {
        return attribute.isNumeric() || getUseBinarySplits() ? 2 : attribute.numValues();
    }

    private void initializeSplitProbabilityArrays(Attribute attribute) {
        int numChildren = getNumChildren(attribute);
        if (getUseBinarySplits()) {
            if (probabilitiesMatrix == null) {
                probabilitiesMatrix = new double[numChildren][data.numClasses()];
                childrenSizes = new int[numChildren];
            } else {
                for (double[] probabilitiesArray : probabilitiesMatrix) {
                    Arrays.fill(probabilitiesArray, 0);
                }
                Arrays.fill(childrenSizes, 0);
            }
        } else {
            probabilitiesMatrix = new double[numChildren][data.numClasses()];
            childrenSizes = new int[numChildren];
        }
    }

    protected final void calculateSplitProbabilities(TreeNode x) {
        initializeSplitProbabilityArrays(x.getRule().attribute());
        int[] objs = x.objects();
        int count = x.objectsNum();
        AbstractRule rule = x.getRule();
        for (int i = 0; i < count; i++) {
            int objIndex = objs[i];
            int k = rule.getChild(filteredData.instance(objIndex));
            probabilitiesMatrix[k][classValues[objIndex]]++;
            childrenSizes[k]++;
        }
    }

    private void initSplitProbabilitiesForNumericAttribute(TreeNode x) {
        initializeSplitProbabilityArrays(x.getRule().attribute());
        int[] objs = x.objects();
        int count = x.objectsNum();
        for (int i = 0; i < count; i++) {
            int cls = classValues[objs[i]];
            probabilitiesMatrix[1][cls]++;
            childrenSizes[1]++;
        }
    }

    private void processNumericSplit(Attribute a, SplitAlgorithm splitAlgorithm, SplitDescriptor split) {
        TreeNode x = split.getNode();
        int count = x.objectsNum();
        int[] objs = x.objects();
        for (int i = 0; i < count; i++) {
            int idx = objs[i];
            sortIndicesBuffer[i] = idx;
            sortValuesBuffer[i] = filteredData.instance(idx).value(a);
        }
        quickSort(sortValuesBuffer, sortIndicesBuffer, 0, count - 1);
        NumericRule rule = new NumericRule(a);
        double optThreshold = 0.0;
        x.rule = rule;
        initSplitProbabilitiesForNumericAttribute(x);
        int last = 0;
        for (int i = 0; i < count - 1; i++) {
            double threshold = (sortValuesBuffer[i] + sortValuesBuffer[i + 1]) / 2.0;
            rule.setMeanValue(threshold);
            while (last < count && sortValuesBuffer[last] <= threshold) {
                int cls = classValues[sortIndicesBuffer[last]];
                probabilitiesMatrix[0][cls]++;
                childrenSizes[0]++;
                probabilitiesMatrix[1][cls]--;
                childrenSizes[1]--;
                last++;
            }
            double measure = splitAlgorithm.getMeasure(x);
            if (splitAlgorithm.isBetterSplit(split.getCurrentMeasure(), measure)) {
                split.setParams(measure, x.getRule());
                optThreshold = threshold;
            }
        }
        rule.setMeanValue(optThreshold);
    }

    private static void quickSort(double[] values, int[] indices, int low, int high) {
        while (low < high) {
            if (high - low < 16) {
                insertionSort(values, indices, low, high);
                return;
            }
            int pivotIndex = partition(values, indices, low, high);
            if (pivotIndex - low < high - pivotIndex) {
                quickSort(values, indices, low, pivotIndex - 1);
                low = pivotIndex + 1;
            } else {
                quickSort(values, indices, pivotIndex + 1, high);
                high = pivotIndex - 1;
            }
        }
    }

    private static void insertionSort(double[] values, int[] indices, int low, int high) {
        for (int i = low + 1; i <= high; i++) {
            double v = values[i];
            int idx = indices[i];
            int j = i - 1;
            while (j >= low && values[j] > v) {
                values[j + 1] = values[j];
                indices[j + 1] = indices[j];
                j--;
            }
            values[j + 1] = v;
            indices[j + 1] = idx;
        }
    }

    private static int partition(double[] values, int[] indices, int low, int high) {
        int mid = (low + high) >>> 1;
        double pivot = values[mid];
        swap(values, indices, mid, high);
        int storeIndex = low;
        for (int i = low; i < high; i++) {
            if (values[i] < pivot) {
                swap(values, indices, i, storeIndex);
                storeIndex++;
            }
        }
        swap(values, indices, storeIndex, high);
        return storeIndex;
    }

    private static void swap(double[] values, int[] indices, int i, int j) {
        double tmpVal = values[i];
        values[i] = values[j];
        values[j] = tmpVal;
        int tmpIdx = indices[i];
        indices[i] = indices[j];
        indices[j] = tmpIdx;
    }

    private void processNominalSplit(Attribute a, SplitAlgorithm splitAlgorithm, SplitDescriptor split) {
        TreeNode x = split.getNode();
        x.rule = new NominalRule(a);
        calculateSplitProbabilities(x);
        double measure = splitAlgorithm.getMeasure(x);
        if (splitAlgorithm.isBetterSplit(split.getCurrentMeasure(), measure)) {
            split.setParams(measure, x.getRule());
        }
    }

    private void processBinarySplit(Attribute a, SplitAlgorithm splitAlgorithm, SplitDescriptor split) {
        TreeNode x = split.getNode();
        int[] values = new int[a.numValues()];
        int[] optValues = null;
        BinaryRule rule = new BinaryRule(a, values);
        x.rule = rule;
        for (int i = 1; i <= a.numValues() / 2; i++) {
            for (int j = 0; j < values.length; j++) {
                values[j] = j < i ? 1 : 0;
            }
            int[] currentOptValues = findOptimalBinarySplit(splitAlgorithm, split, values);
            if (currentOptValues != null) {
                optValues = currentOptValues;
            }
        }
        rule.setCodes(optValues);
    }

    private void processRandomSplit(Attribute a, SplitAlgorithm splitAlgorithm, SplitDescriptor split, int k) {
        if (a.isNumeric()) {
            processNumericRandomSplit(a, splitAlgorithm, split, k);
        } else {
            processNominalRandomSplit(a, splitAlgorithm, split, k);
        }
    }

    private void processNumericRandomSplit(Attribute a, SplitAlgorithm splitAlgorithm, SplitDescriptor split, int k) {
        TreeNode x = split.getNode();
        int[] objs = x.objects();
        int count = x.objectsNum();
        double minAttrValue = Double.POSITIVE_INFINITY;
        double maxAttrValue = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            double val = filteredData.instance(objs[i]).value(a);
            if (val < minAttrValue) {
                minAttrValue = val;
            }
            if (val > maxAttrValue) {
                maxAttrValue = val;
            }
        }
        NumericRule rule = new NumericRule(a);
        double optThreshold = 0.0;
        x.rule = rule;
        for (int i = 0; i < k; i++) {
            rule.setMeanValue(NumberGenerator.random(random, minAttrValue, maxAttrValue));
            calculateSplitProbabilities(x);
            double measure = splitAlgorithm.getMeasure(x);
            if (splitAlgorithm.isBetterSplit(split.getCurrentMeasure(), measure)) {
                split.setParams(measure, x.getRule());
                optThreshold = rule.getMeanValue();
            }
        }
        rule.setMeanValue(optThreshold);
    }

    private void processNominalRandomSplit(Attribute a, SplitAlgorithm splitAlgorithm, SplitDescriptor split, int k) {
        TreeNode x = split.getNode();
        if (k < Math.pow(2, a.numValues() - 1.0) - 1) {
            int[] values = new int[a.numValues()];
            int[] optValues = null;
            BinaryRule rule = new BinaryRule(a, values);
            x.rule = rule;
            for (int i = 0; i < k; i++) {
                Arrays.fill(values, 0);
                int subSetSize = random.nextInt(a.numValues() - 1) + 1;
                while (subSetSize != 0) {
                    int randomIndex = random.nextInt(values.length);
                    if (values[randomIndex] == 0) {
                        values[randomIndex] = 1;
                        subSetSize--;
                    }
                }
                int[] currentOptValues = findOptimalBinarySplit(splitAlgorithm, split, values);
                if (currentOptValues != null) {
                    optValues = currentOptValues;
                }
            }
            rule.setCodes(optValues);
        } else {
            processBinarySplit(a, splitAlgorithm, split);
        }
    }

    private int[] findOptimalBinarySplit(SplitAlgorithm splitAlgorithm, SplitDescriptor splitDescriptor, int[] values) {
        int[] optValues = null;
        TreeNode x = splitDescriptor.getNode();
        PermutationsSearcher permutationsSearch = new PermutationsSearcher();
        permutationsSearch.setValues(values);
        while (permutationsSearch.nextPermutation()) {
            calculateSplitProbabilities(x);
            double measure = splitAlgorithm.getMeasure(x);
            if (splitAlgorithm.isBetterSplit(splitDescriptor.getCurrentMeasure(), measure)) {
                splitDescriptor.setParams(measure, x.getRule());
                optValues = Arrays.copyOf(values, values.length);
            }
        }
        return optValues;
    }

    private void createDecisionTree(TreeNode x) {
        doSplit(x);
        if (!x.isLeaf()) {
            x.clearObjects();
            for (TreeNode c : x.children()) {
                createDecisionTree(c);
            }
        }
        depth = Integer.max(depth, x.depth);
    }

    protected boolean isSplit(SplitDescriptor splitDescriptor) {
        return splitDescriptor.getNode().isSplit(minObj);
    }

    private void setAsLeaf(TreeNode x) {
        x.setLeaf();
        calculateNodeProbabilities(x);
        double[] classProbabilities = Arrays.copyOf(probabilities, probabilities.length);
        x.setClassProbabilities(classProbabilities);
        x.clearObjects();
        numLeaves++;
    }

    private void doSplit(TreeNode x) {
        if (x.isMaxDepth(maxDepth) || x.isMinObj(minObj) || isClean(x)) {
            setAsLeaf(x);
        } else {
            splitAlgorithm.preProcess(x);
            SplitDescriptor split = createOptSplit(x);
            x.rule = split.rule;
            createChildren(x, getNumChildren(x.getRule().attribute()));
            if (isSplit(split)) {
                numNodes += x.childrenNum();
                setClasses(x);
            } else {
                setAsLeaf(x);
            }
        }
    }

    private SplitDescriptor createOptSplit(TreeNode x) {
        SplitDescriptor split = new SplitDescriptor(x, splitAlgorithm.getMaxMeasure());
        for (Enumeration<Attribute> e = attributes(); e.hasMoreElements(); ) {
            Attribute a = e.nextElement();
            if (isUseRandomSplits()) {
                processRandomSplit(a, splitAlgorithm, split, numRandomSplits);
            } else {
                if (a.isNumeric()) {
                    processNumericSplit(a, splitAlgorithm, split);
                } else {
                    if (getUseBinarySplits()) {
                        processBinarySplit(a, splitAlgorithm, split);
                    } else {
                        processNominalSplit(a, splitAlgorithm, split);
                    }
                }
            }
        }
        return split;
    }

    protected final void calculateNodeProbabilities(TreeNode x) {
        Arrays.fill(probabilities, 0);
        int count = x.objectsNum();
        if (count > 0) {
            int[] objs = x.objects();
            for (int i = 0; i < count; i++) {
                probabilities[classValues[objs[i]]]++;
            }
            if (!Utils.eq(Utils.sum(probabilities), 0)) {
                Utils.normalize(probabilities);
            }
        }
    }

    private double classValue(TreeNode x) {
        double classValue = 0.0;
        double max = -Double.MAX_VALUE;
        calculateNodeProbabilities(x);
        for (int k = 0; k < probabilities.length; k++) {
            if (probabilities[k] > max) {
                max = probabilities[k];
                classValue = k;
            }
        }
        for (int i = 0; i < probabilities.length - 1; i++) {
            if (probabilities[i] != probabilities[i + 1]) {
                return classValue;
            }
        }
        return x.parent != null ? x.parent.classValue() : classValue;
    }

    private double calculateNodeError(TreeNode x) {
        int[] objs = x.objects();
        int count = x.objectsNum();
        int targetClass = (int) x.classValue();
        int errors = 0;
        for (int i = 0; i < count; i++) {
            if (classValues[objs[i]] != targetClass) {
                errors++;
            }
        }
        return (double) errors / count;
    }

    private boolean isClean(TreeNode x) {
        int count = x.objectsNum();
        if (count <= 1) {
            return true;
        }
        int[] objs = x.objects();
        int firstClass = classValues[objs[0]];
        for (int i = 1; i < count; i++) {
            if (classValues[objs[i]] != firstClass) {
                return false;
            }
        }
        return true;
    }

    private void setChildren(TreeNode x) {
        for (int i = 0; i < x.childrenNum(); i++) {
            x.setChild(i, new TreeNode(x));
            x.getChild(i).setDepth(x.getDepth() + 1);
        }
    }

    private void setClasses(TreeNode x) {
        for (TreeNode child : x.children()) {
            child.setClassValue(classValue(child));
            double nodeError = calculateNodeError(child);
            child.setNodeError(nodeError);
            child.setNodeSize(child.objectsNum());
        }
    }

    private void addObjects(TreeNode x) {
        int[] objs = x.objects();
        int count = x.objectsNum();
        AbstractRule rule = x.getRule();
        for (int i = 0; i < count; i++) {
            int objIndex = objs[i];
            int k = rule.getChild(filteredData.instance(objIndex));
            x.getChild(k).addObject(objIndex);
        }
    }

    protected final void createChildren(TreeNode x, int childrenNum) {
        x.child = new TreeNode[childrenNum];
        setChildren(x);
        addObjects(x);
    }

    protected final Enumeration<Attribute> attributes() {
        if (isRandomTree()) {
            if (numRandomAttr == 0 || numRandomAttr == data.numAttributes() - 1) {
                return data.enumerateAttributes();
            } else {
                return new RandomAttributesEnumeration(data, numRandomAttr, random);
            }
        } else {
            return data.enumerateAttributes();
        }
    }
}