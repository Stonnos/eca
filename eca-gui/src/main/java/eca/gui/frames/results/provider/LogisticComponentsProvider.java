package eca.gui.frames.results.provider;

import eca.filter.LogisticFilter;
import eca.gui.frames.results.model.ComponentModel;
import eca.gui.tables.LogisticCoefficientsTable;
import eca.regression.Logistic;
import weka.core.Instances;

import javax.swing.*;
import java.util.List;

/**
 * @author Roman Batygin
 */
public class LogisticComponentsProvider extends EvaluationResultsComponentsProvider<Logistic> {

    private static final String LOGISTIC_COEFFICIENTS_TAB_TITLE = "Оценки коэффициентов";

    private final LogisticFilter logisticFilter = new LogisticFilter();

    public LogisticComponentsProvider() {
        super(Logistic.class);
    }

    @Override
    public List<ComponentModel> getComponents(Logistic classifier,
                                              Instances data,
                                              int maxFractionDigits,
                                              JFrame parent) throws Exception {
        Instances logisticTrainingData = logisticFilter.filterInstances(data);
        ComponentModel coefficientsModel =
                createLogisticCoefficientsModel(classifier, logisticTrainingData, maxFractionDigits);
        return List.of(coefficientsModel);
    }

    private ComponentModel createLogisticCoefficientsModel(Logistic classifier, Instances data, int maxFractionDigits) {
        LogisticCoefficientsTable logisticCoefficientsTable =
                new LogisticCoefficientsTable(classifier, data, maxFractionDigits);
        JScrollPane coefficientsPane = new JScrollPane(logisticCoefficientsTable);
        return new ComponentModel(LOGISTIC_COEFFICIENTS_TAB_TITLE, coefficientsPane);
    }
}
