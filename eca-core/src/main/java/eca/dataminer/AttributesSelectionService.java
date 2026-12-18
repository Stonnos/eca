package eca.dataminer;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import weka.attributeSelection.AttributeSelection;
import weka.attributeSelection.InfoGainAttributeEval;
import weka.attributeSelection.Ranker;
import weka.core.Instances;

import java.util.ArrayList;
import java.util.List;

/**
 * Service for attribute selection and ranking using Weka algorithms.
 *
 * @author Roman Batygin
 */
public class AttributesSelectionService {

    /**
     * Represents a ranked attribute with its evaluation score and selection state.
     */
    @Getter
    @AllArgsConstructor
    public static class AttributeRankItem {
        private final int index;
        private final String name;
        private final double infoGain;
        @Setter
        private boolean selected;
    }

    /**
     * Evaluates and ranks dataset attributes using Information Gain with respect to the class attribute.
     * Attributes with a positive Information Gain score are marked as selected by default.
     *
     * @param data the dataset containing attributes and a defined class index
     * @return a list of ranked attribute items sorted in descending order of importance
     * @throws Exception if the class index is not set or an error occurs during attribute evaluation
     */
    public List<AttributeRankItem> evaluateInfoGain(Instances data) throws Exception {
        if (data.classIndex() == -1) {
            throw new IllegalArgumentException("Class index is not defined!");
        }

        AttributeSelection selector = new AttributeSelection();
        InfoGainAttributeEval evaluator = new InfoGainAttributeEval();
        Ranker search = new Ranker();

        selector.setEvaluator(evaluator);
        selector.setSearch(search);
        selector.SelectAttributes(data);

        double[][] ranked = selector.rankedAttributes();
        List<AttributeRankItem> items = new ArrayList<>(ranked.length);

        for (double[] row : ranked) {
            int attrIndex = (int) row[0];
            double score = row[1];
            String attrName = data.attribute(attrIndex).name();
            // Select attributes with positive information gain by default
            items.add(new AttributeRankItem(attrIndex, attrName, score, score > 0.0));
        }
        return items;
    }
}
