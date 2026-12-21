package eca.core;

import eca.core.evaluation.Evaluation;
import eca.core.evaluation.EvaluationMethod;
import eca.core.model.ClassificationModel;
import eca.data.file.resource.FileResource;
import eca.ensemble.AdaBoostClassifier;
import eca.ensemble.ClassifiersSet;
import eca.ensemble.ModifiedHeterogeneousClassifier;
import eca.ensemble.RandomNetworks;
import eca.ensemble.StackingClassifier;
import eca.ensemble.forests.ExtraTreesClassifier;
import eca.ensemble.forests.RandomForests;
import eca.ensemble.sampling.SamplingMethod;
import eca.metrics.KNearestNeighbours;
import eca.neural.NeuralNetwork;
import eca.regression.Logistic;
import eca.trees.C45;
import eca.trees.CART;
import eca.trees.CHAID;
import eca.trees.ID3;
import eca.trees.J48;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import weka.classifiers.AbstractClassifier;
import weka.classifiers.Classifier;
import weka.core.Instance;
import weka.core.Instances;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static eca.TestHelperUtils.DATA_IRIS_XLS;
import static eca.TestHelperUtils.loadInstances;
import static eca.core.evaluation.EvaluationService.evaluateModel;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit test for classifier model compression and serialization.
 *
 * @author Roman Batygin
 */
class ModelCompressorTest {

    private static final int MAXIMUM_FRACTION_DIGITS = 4;
    private static final int SEED = 1;
    private static final double DELTA = 1e-6;
    private static final int NUM_FOLDS = 10;
    private static final int NUM_TESTS = 1;

    @TempDir
    Path tempDir;

    private Instances baseInstances;

    @BeforeEach
    void init() {
        baseInstances = loadInstances(DATA_IRIS_XLS);
    }

    @Test
    void testCompressClassifierModels() throws Exception {
        for (Classifier classifier : createClassifiers()) {
            String classifierName = classifier.getClass().getSimpleName();
            Instances trainData = new Instances(baseInstances);

            Evaluation evaluation = evaluateModel(classifier, trainData, EvaluationMethod.CROSS_VALIDATION,
                    NUM_FOLDS, NUM_TESTS, SEED);
            var expected = new ClassificationModel((AbstractClassifier) classifier, trainData, evaluation,
                    MAXIMUM_FRACTION_DIGITS);

            // Capture predictions before model compression
            List<Double> expectedClasses = new ArrayList<>(baseInstances.numInstances());
            List<double[]> expectedDistributions = new ArrayList<>(baseInstances.numInstances());
            for (int i = 0; i < baseInstances.numInstances(); i++) {
                Instance instance = baseInstances.instance(i);
                expectedClasses.add(classifier.classifyInstance(instance));
                expectedDistributions.add(classifier.distributionForInstance(instance));
            }

            // Serialize original model to compare file sizes
            File originalModelFile = tempDir.resolve(classifierName + "-original.model").toFile();
            ModelSerializationHelper.serialize(originalModelFile, expected);

            // Compress model and clear training dataset rows
            trainData.delete();
            if (classifier instanceof Compressible compressible) {
                compressible.compress();
            }

            // Serialize and deserialize compressed model
            File compressedModelFile = tempDir.resolve(classifierName + "-compressed.model").toFile();
            ModelSerializationHelper.serialize(compressedModelFile, expected);

            ClassificationModel actual =
                    ModelSerializationHelper.deserialize(new FileResource(compressedModelFile),
                            ClassificationModel.class);

            // Verify metadata, file size reduction, and identical inference predictions
            assertNotNull(actual, "Deserialized model must not be null for " + classifierName);
            assertTrue(compressedModelFile.length() <= originalModelFile.length(),
                    "Compressed model must not be larger than original for " + classifierName);
            assertEquals(expected.getMaximumFractionDigits(), actual.getMaximumFractionDigits(), classifierName);
            assertEquals(expected.getEvaluation().getData().relationName(),
                    actual.getEvaluation().getData().relationName(), classifierName);
            assertEquals(expected.getEvaluation().pctCorrect(), actual.getEvaluation().pctCorrect(), classifierName);

            Classifier actualClassifier = actual.getClassifier();
            for (int i = 0; i < baseInstances.numInstances(); i++) {
                Instance instance = baseInstances.instance(i);
                assertEquals(expectedClasses.get(i), actualClassifier.classifyInstance(instance), DELTA,
                        "Mismatch in classifyInstance for " + classifierName + " at index " + i);
                assertArrayEquals(expectedDistributions.get(i), actualClassifier.distributionForInstance(instance),
                        DELTA,
                        "Mismatch in distributionForInstance for " + classifierName + " at index " + i);
            }
        }
    }

    private static List<Classifier> createClassifiers() {
        return List.of(
                new CART(),
                new C45(),
                new ID3(),
                new CHAID(),
                new J48(),
                new Logistic(),
                new KNearestNeighbours(),
                createNeuralNetwork(),
                createRandomForests(),
                createExtraTrees(),
                createRandomNetworks(),
                createAdaBoost(),
                createStacking(),
                createModifiedHeterogeneous()
        );
    }

    private static NeuralNetwork createNeuralNetwork() {
        NeuralNetwork nn = new NeuralNetwork();
        nn.setSeed(SEED);
        return nn;
    }

    private static RandomForests createRandomForests() {
        RandomForests rf = new RandomForests();
        rf.setNumIterations(10);
        rf.setSeed(SEED);
        return rf;
    }

    private static ExtraTreesClassifier createExtraTrees() {
        ExtraTreesClassifier et = new ExtraTreesClassifier();
        et.setNumIterations(10);
        et.setSeed(SEED);
        return et;
    }

    private static RandomNetworks createRandomNetworks() {
        RandomNetworks rn = new RandomNetworks();
        rn.setNumIterations(5);
        rn.setSeed(SEED);
        return rn;
    }

    private static AdaBoostClassifier createAdaBoost() {
        AdaBoostClassifier adaBoost = new AdaBoostClassifier(createBaseClassifiersSet());
        adaBoost.setNumIterations(5);
        adaBoost.setSeed(SEED);
        return adaBoost;
    }

    private static StackingClassifier createStacking() {
        StackingClassifier stacking = new StackingClassifier(true);
        stacking.setNumFolds(5);
        stacking.setSeed(SEED);
        stacking.setClassifiers(createBaseClassifiersSet());
        stacking.setMetaClassifier(new Logistic());
        return stacking;
    }

    private static ModifiedHeterogeneousClassifier createModifiedHeterogeneous() {
        ModifiedHeterogeneousClassifier classifier = new ModifiedHeterogeneousClassifier(createBaseClassifiersSet());
        classifier.setNumIterations(10);
        classifier.setSamplingMethod(SamplingMethod.BAGGING);
        classifier.setSeed(SEED);
        return classifier;
    }

    private static ClassifiersSet createBaseClassifiersSet() {
        ClassifiersSet set = new ClassifiersSet();
        set.addClassifier(new CART());
        set.addClassifier(new Logistic());
        set.addClassifier(new C45());
        set.addClassifier(new ID3());
        set.addClassifier(new CHAID());
        set.addClassifier(new KNearestNeighbours());
        set.addClassifier(createNeuralNetwork());
        return set;
    }
}
