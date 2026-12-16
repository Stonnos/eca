/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package eca.gui.frames.results;

import com.google.common.collect.ImmutableList;
import eca.config.registry.SingletonRegistry;
import eca.core.ModelSerializationHelper;
import eca.core.evaluation.Evaluation;
import eca.core.model.ClassificationModel;
import eca.gui.PanelBorderUtils;
import eca.gui.actions.CallbackAction;
import eca.gui.choosers.SaveModelChooser;
import eca.gui.choosers.SaveResultsChooser;
import eca.gui.dialogs.LoadDialog;
import eca.gui.frames.AttributesStatisticsFrame;
import eca.gui.frames.HtmlFrame;
import eca.gui.frames.InstancesFrame;
import eca.gui.frames.results.model.ComponentModel;
import eca.gui.listeners.ReferenceListener;
import eca.gui.logging.LoggerUtils;
import eca.gui.panels.ClassifyInstancePanel;
import eca.gui.panels.ROCCurvePanel;
import eca.gui.service.ClassifierIndexerService;
import eca.gui.service.ExecutorService;
import eca.gui.tables.ClassificationCostsMatrix;
import eca.gui.tables.ClassifyInstanceTable;
import eca.gui.tables.JDataTableBase;
import eca.gui.tables.LogisticCoefficientsTable;
import eca.gui.tables.MisClassificationMatrix;
import eca.gui.tables.models.EvaluationStatisticsModel;
import eca.model.ReferenceWrapper;
import eca.neural.NetworkVisualizer;
import eca.neural.NeuralNetwork;
import eca.regression.Logistic;
import eca.report.ReportGenerator;
import eca.report.evaluation.EvaluationReportHelper;
import eca.report.model.AttachmentImage;
import eca.report.model.DecisionTreeReport;
import eca.report.model.EvaluationReport;
import eca.report.model.LogisticCoefficientsModel;
import eca.report.model.LogisticReport;
import eca.report.model.NeuralNetworkReport;
import eca.roc.RocCurve;
import eca.text.NumericFormatFactory;
import eca.trees.DecisionTreeClassifier;
import eca.trees.TreeVisualizer;
import eca.util.Entry;
import jiconfont.icons.font_awesome.FontAwesome;
import jiconfont.swing.IconFontSwing;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import weka.classifiers.AbstractClassifier;
import weka.classifiers.Classifier;
import weka.core.Instances;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.text.DecimalFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static eca.gui.ButtonUtils.createButton;
import static eca.gui.GuiUtils.ICON_SIZE;
import static eca.gui.GuiUtils.createPersistentCheckBoxMenuItem;
import static eca.gui.GuiUtils.removeComponents;
import static eca.gui.dictionary.KeyStrokes.REFERENCE_MENU_KEY_STROKE;
import static eca.gui.dictionary.KeyStrokes.SAVE_FILE_MENU_KEY_STROKE;
import static eca.util.MessageTextUtils.MODEL_EMPTY_DATASET;

/**
 * Classification results frame.
 *
 * @author Roman Batygin
 */
@Slf4j
public class ClassificationResultsFrameBase extends JFrame {

    private static final String RESULTS_TEXT = "Результаты классификации";
    private static final String STATISTICS_TEXT = "Статистика";
    private static final String MATRIX_TEXT = "Матрица классификации";
    private static final String ROC_CURVES_TEXT = "ROC кривые";
    private static final String CLASSIFY_TAB_TITLE = "Классификация";
    private static final String SAVE_RESULTS_BUTTON_TEXT = "Сохранить отчет";
    private static final int DEFAULT_WIDTH = 875;
    private static final int DEFAULT_HEIGHT = 650;
    private static final String FILE_MENU_TEXT = "Файл";
    private static final String SERVICE_MENU_TEXT = "Сервис";
    private static final String REFERENCE_MENU_TEXT = "Справка";
    private static final String SAVE_MODEL_MENU_TEXT = "Сохранить модель";
    private static final String INPUT_OPTIONS_MENU_TEXT = "Входные параметры модели";
    private static final String SHOW_REFERENCE_MENU_TEXT = "Показать справку";
    private static final String INITIAL_DATA_MENU_TEXT = "Исходные данные";
    private static final String ATTR_STATISTICS_MENU_TEXT = "Статистика по атрибутам";
    private static final String SAVE_REPORT_TITLE =
            "Пожалуйста подождите, идет сохранение результатов классификации...";
    private static final String SAVE_MODEL_TITLE = "Пожалуйста подождите, идет сохранение модели...";
    private static final int ATTACHMENT_TAB_INDEX = 3;
    private static final int STATISTICS_TAB_INDEX = 0;
    private static final int CLASSIFY_INSTANCE_TAB_INDEX = 1;
    private static final int ROC_CURVE_TAB_INDEX = 2;
    private static final Dimension SAVE_RESULTS_BUTTON_DIMENSION = new Dimension(160, 25);
    private static final Dimension REPORT_OPTIONS_BUTTON_DIMENSION = new Dimension(35, 25);
    private static final String INCLUDE_MODEL_IN_REPORT_LABEL = "Визуализация модели";
    private static final String INCLUDE_ROC_CURVE_IN_REPORT_LABEL = "ROC-кривые";
    private static final String REPORT_OPTIONS_TOOLTIP_TEXT = "Настройки разделов отчета";

    private final Date creationDate = new Date();
    private final ReferenceWrapper<Classifier> classifier;
    private Instances data;
    private final ReferenceWrapper<Evaluation> evaluation;
    private final int digits;
    private final DecimalFormat decimalFormat = NumericFormatFactory.getInstance();
    private JTabbedPane pane;
    private JScrollPane resultPane;

    private EvaluationStatisticsModel evaluationStatisticsModel;

    private ROCCurvePanel rocCurvePanel;

    private HtmlFrame inputParamInfo;

    private InstancesFrame dataFrame;
    private AttributesStatisticsFrame attributesStatisticsFrame;

    private JMenuItem inputMenu;

    private JMenuItem modelAttachmentItem;

    private final EvaluationReportOptions reportOptions =
            new EvaluationReportOptions(true, true);

    public ClassificationResultsFrameBase(JFrame parent,
                                          String title,
                                          ReferenceWrapper<Classifier> classifier,
                                          Instances data,
                                          Evaluation evaluation,
                                          int digits) {
        this.classifier = classifier;
        this.data = data;
        this.setTitle(title);
        this.setIconImage(parent.getIconImage());
        this.evaluation = new ReferenceWrapper<>(evaluation);
        this.digits = digits;
        this.decimalFormat.setMaximumFractionDigits(digits);
        this.createGUI();
        this.createMenuBar();
        this.addWindowClosingListener();
        this.setLocationRelativeTo(parent);
    }

    public Date getCreationDate() {
        return creationDate;
    }

    public Classifier classifier() {
        return classifier.getItem();
    }

    public Instances data() {
        return data;
    }

    public Evaluation evaluation() {
        return evaluation.getItem();
    }


    public void setEvaluationStatisticsModel(EvaluationStatisticsModel evaluationStatisticsModel) {
        this.evaluationStatisticsModel = evaluationStatisticsModel;
        JTable evaluationStatisticsTable = createEvaluationStatisticsTable();
        resultPane.setViewportView(evaluationStatisticsTable);
    }

    public void setEvaluationResultsComponents(List<ComponentModel> componentModels) {
        Objects.requireNonNull(componentModels, "Components isn't specified!");
        componentModels.forEach(componentModel -> pane.add(componentModel.getTitle(), componentModel.getComponent()));
        if (modelAttachmentItem != null) {
            modelAttachmentItem.setVisible(pane.getTabCount() > ATTACHMENT_TAB_INDEX);
        }
    }

    private JTable createEvaluationStatisticsTable() {
        JDataTableBase dataTableBase = new JDataTableBase(evaluationStatisticsModel);
        dataTableBase.setAutoResizeOff(false);
        dataTableBase.setRowSelectionAllowed(false);
        dataTableBase.setToolTipText(ReportGenerator.getClassifierInputOptionsAsHtml(classifier.getItem(), false));
        return dataTableBase;
    }

    private void createMenuBar() {
        JMenuBar menu = new JMenuBar();
        JMenu fileMenu = new JMenu(FILE_MENU_TEXT);
        JMenu serviceMenu = new JMenu(SERVICE_MENU_TEXT);
        JMenu helpMenu = new JMenu(REFERENCE_MENU_TEXT);
        JMenuItem saveModelMenu = new JMenuItem(SAVE_MODEL_MENU_TEXT);
        saveModelMenu.setIcon(IconFontSwing.buildIcon(FontAwesome.FLOPPY_O, ICON_SIZE, Color.BLUE));
        inputMenu = new JMenuItem(INPUT_OPTIONS_MENU_TEXT);
        JMenuItem refMenu = new JMenuItem(SHOW_REFERENCE_MENU_TEXT);
        refMenu.setAccelerator(KeyStroke.getKeyStroke(REFERENCE_MENU_KEY_STROKE));
        JMenuItem dataMenu = new JMenuItem(INITIAL_DATA_MENU_TEXT);
        dataMenu.setIcon(IconFontSwing.buildIcon(FontAwesome.TABLE, ICON_SIZE));
        JMenuItem statMenu = new JMenuItem(ATTR_STATISTICS_MENU_TEXT);
        statMenu.setIcon(IconFontSwing.buildIcon(FontAwesome.BAR_CHART, ICON_SIZE));

        saveModelMenu.setAccelerator(KeyStroke.getKeyStroke(SAVE_FILE_MENU_KEY_STROKE));

        ActionListener saveModelActionListener = new SaveModelListener();
        saveModelMenu.addActionListener(saveModelActionListener);
        ActionListener classifierInputOptionsInfoActionListener = new ClassifierInputOptionsInfoListener();
        inputMenu.addActionListener(classifierInputOptionsInfoActionListener);
        inputMenu.setIcon(IconFontSwing.buildIcon(FontAwesome.INFO, ICON_SIZE));
        ActionListener refActionListener = new ReferenceListener(ClassificationResultsFrameBase.this);
        refMenu.addActionListener(refActionListener);
        if (data.numInstances() > 0) {
            ActionListener dataInfoActionListener = new DataInfoActionListener();
            dataMenu.addActionListener(dataInfoActionListener);

            ActionListener attributeStatsActionListener = new AttributeStatsActionListener();
            statMenu.addActionListener(attributeStatsActionListener);
        } else {
            dataMenu.setEnabled(false);
            dataMenu.setToolTipText(MODEL_EMPTY_DATASET);
            statMenu.setEnabled(false);
            statMenu.setToolTipText(MODEL_EMPTY_DATASET);
        }

        fileMenu.add(saveModelMenu);
        serviceMenu.add(dataMenu);
        serviceMenu.add(inputMenu);
        serviceMenu.add(statMenu);
        helpMenu.add(refMenu);
        menu.add(fileMenu);
        menu.add(serviceMenu);
        menu.add(helpMenu);
        this.setJMenuBar(menu);
    }

    private void createGUI() {
        this.setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        pane = new JTabbedPane();
        JPanel resultPanel = new JPanel(new GridBagLayout());
        resultPane = new JScrollPane();
        resultPane.setBorder(PanelBorderUtils.createTitledBorder(STATISTICS_TEXT));
        MisClassificationMatrix misClassificationMatrix = new MisClassificationMatrix(evaluation);
        JScrollPane misClassPane = new JScrollPane(misClassificationMatrix);
        misClassPane.setBorder(PanelBorderUtils.createTitledBorder(MATRIX_TEXT));

        ClassificationCostsMatrix classificationCostsMatrix = new ClassificationCostsMatrix(evaluation, digits);
        JScrollPane costsPane = new JScrollPane(classificationCostsMatrix);
        costsPane.setBorder(PanelBorderUtils.
                createTitledBorder(RESULTS_TEXT));

        resultPanel.add(resultPane, new GridBagConstraints(0, 0, 1, 1, 1, 0.5,
                GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(5, 0, 5, 0), 0, 0));
        resultPanel.add(costsPane, new GridBagConstraints(0, 1, 1, 1, 1, 0.25,
                GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(5, 0, 5, 0), 0, 0));
        resultPanel.add(misClassPane, new GridBagConstraints(0, 2, 1, 1, 1, 0.25,
                GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(5, 0, 5, 0), 0, 0));

        JButton saveButton = createButton(SAVE_RESULTS_BUTTON_TEXT, SAVE_RESULTS_BUTTON_DIMENSION);
        saveButton.setIcon(IconFontSwing.buildIcon(FontAwesome.FILE_O, ICON_SIZE));
        saveButton.addActionListener(new SaveReportListener());

        JButton reportOptionsButton = new JButton(IconFontSwing.buildIcon(FontAwesome.COG, ICON_SIZE));
        reportOptionsButton.setPreferredSize(REPORT_OPTIONS_BUTTON_DIMENSION);
        reportOptionsButton.setMinimumSize(REPORT_OPTIONS_BUTTON_DIMENSION);
        reportOptionsButton.setMargin(new Insets(0, 0, 0, 0));
        reportOptionsButton.setToolTipText(REPORT_OPTIONS_TOOLTIP_TEXT);

        JPopupMenu reportOptionsMenu = createReportOptionsMenu();
        reportOptionsButton.addActionListener(e -> {
            reportOptionsMenu.pack();
            reportOptionsMenu.show(reportOptionsButton,
                    reportOptionsButton.getWidth() - reportOptionsMenu.getPreferredSize().width,
                    -reportOptionsMenu.getPreferredSize().height - 5);
        });

        JPanel reportButtonsPanel = new JPanel(new GridBagLayout());
        reportButtonsPanel.add(saveButton, new GridBagConstraints(0, 0, 1, 1, 0, 0,
                GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 5), 0, 0));
        reportButtonsPanel.add(reportOptionsButton, new GridBagConstraints(1, 0, 1, 1, 0, 0,
                GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));

        resultPanel.add(reportButtonsPanel, new GridBagConstraints(0, 3, 1, 1, 1, 0,
                GridBagConstraints.EAST, GridBagConstraints.NONE, new Insets(5, 0, 5, 10), 0, 0));

        rocCurvePanel = new ROCCurvePanel(new RocCurve(evaluation.getItem()), this, digits);

        pane.add(RESULTS_TEXT, resultPanel);
        pane.add(CLASSIFY_TAB_TITLE, new ClassifyInstancePanel(
                new ClassifyInstanceTable(data, digits), classifier));
        pane.add(ROC_CURVES_TEXT, rocCurvePanel);
        setIcons();
        this.add(pane);
    }

    private void setIcons() {
        pane.setIconAt(STATISTICS_TAB_INDEX, IconFontSwing.buildIcon(FontAwesome.LIST, ICON_SIZE));
        pane.setIconAt(CLASSIFY_INSTANCE_TAB_INDEX, IconFontSwing.buildIcon(FontAwesome.SITEMAP, ICON_SIZE));
        pane.setIconAt(ROC_CURVE_TAB_INDEX, IconFontSwing.buildIcon(FontAwesome.LINE_CHART, ICON_SIZE));
    }

    private void addWindowClosingListener() {
        this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (inputParamInfo != null) {
                    inputParamInfo.setVisible(false);
                }
                if (dataFrame != null) {
                    dataFrame.setVisible(false);
                }
                if (attributesStatisticsFrame != null) {
                    attributesStatisticsFrame.setVisible(false);
                }
            }
        });
    }

    @Override
    public void dispose() {
        this.classifier.clear();
        this.evaluation.clear();
        this.data = null;
        rocCurvePanel = null;
        closeAdditionalFrames();
        removeComponents(this);
        super.dispose();
    }

    private void closeAdditionalFrames() {
        if (inputParamInfo != null) {
            inputParamInfo.dispose();
        }
        if (dataFrame != null) {
            dataFrame.dispose();
        }
        if (attributesStatisticsFrame != null) {
            attributesStatisticsFrame.dispose();
        }
    }

    private JPopupMenu createReportOptionsMenu() {
        JPopupMenu popupMenu = new JPopupMenu();
        JCheckBoxMenuItem rocItem =
                createPersistentCheckBoxMenuItem(INCLUDE_ROC_CURVE_IN_REPORT_LABEL, reportOptions.isIncludeRocCurves());
        rocItem.addActionListener(e -> reportOptions.setIncludeRocCurves(rocItem.isSelected()));
        modelAttachmentItem = createPersistentCheckBoxMenuItem(INCLUDE_MODEL_IN_REPORT_LABEL,
                reportOptions.isIncludeModelAttachment());
        modelAttachmentItem.addActionListener(
                e -> reportOptions.setIncludeModelAttachment(modelAttachmentItem.isSelected()));
        modelAttachmentItem.setVisible(pane.getTabCount() > ATTACHMENT_TAB_INDEX);
        popupMenu.add(rocItem);
        popupMenu.add(modelAttachmentItem);
        return popupMenu;
    }

    /**
     * Evaluation report options.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    private static class EvaluationReportOptions {
        private boolean includeRocCurves;
        private boolean includeModelAttachment;
    }

    /**
     * Classifier input options info listener.
     */
    private class ClassifierInputOptionsInfoListener implements ActionListener {

        @Override
        public void actionPerformed(ActionEvent e) {
            if (inputParamInfo == null) {
                inputParamInfo = new HtmlFrame(inputMenu.getText(),
                        ReportGenerator.getClassifierInputOptionsAsHtml(classifier.getItem(), true),
                        ClassificationResultsFrameBase.this);
            }
            inputParamInfo.setVisible(true);
        }
    }

    /**
     * Instances info action listener.
     */
    private class DataInfoActionListener implements ActionListener {

        @Override
        public void actionPerformed(ActionEvent e) {
            if (dataFrame == null) {
                dataFrame = new InstancesFrame(data, ClassificationResultsFrameBase.this);
            }
            dataFrame.setVisible(true);
        }
    }

    /**
     * Attributes stats action listener.
     */
    private class AttributeStatsActionListener implements ActionListener {

        @Override
        public void actionPerformed(ActionEvent e) {
            if (attributesStatisticsFrame == null) {
                attributesStatisticsFrame =
                        new AttributesStatisticsFrame(data, ClassificationResultsFrameBase.this, digits);
            }
            attributesStatisticsFrame.setVisible(true);
        }
    }

    /**
     * Save classifier model action listener.
     */
    private class SaveModelListener implements ActionListener {

        @Override
        public void actionPerformed(ActionEvent evt) {
            try {
                SaveModelChooser fileChooser = SingletonRegistry.getSingleton(SaveModelChooser.class);
                fileChooser.setSelectedFile(new File(ClassifierIndexerService.getIndex(classifier())));
                File file = fileChooser.getSelectedFile(ClassificationResultsFrameBase.this);
                if (file != null) {
                    ClassificationModel classificationModel =
                            new ClassificationModel((AbstractClassifier) classifier.getItem(), data,
                                    evaluation.getItem(), digits);
                    CallbackAction action = () -> ModelSerializationHelper.serialize(file, classificationModel);
                    LoadDialog loadDialog = new LoadDialog(ClassificationResultsFrameBase.this,
                            action, SAVE_MODEL_TITLE, false);
                    ExecutorService.process(loadDialog, ClassificationResultsFrameBase.this);
                }
            } catch (Exception e) {
                LoggerUtils.error(log, e);
                JOptionPane.showMessageDialog(ClassificationResultsFrameBase.this, e.getMessage(),
                        null, JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /**
     * Action listener for saving evaluation results report.
     */
    private class SaveReportListener implements ActionListener {

        List<EvaluationReportDataProvider> evaluationReportDataProviders =
                ImmutableList.of(new DecisionTreeReportDataProvider(), new NeuralNetworkDataProvider(),
                        new LogisticDataProvider());
        DefaultEvaluationReportDataProvider defaultEvaluationReportDataProvider =
                new DefaultEvaluationReportDataProvider();

        @Override
        public void actionPerformed(ActionEvent event) {
            File file;
            try {
                SaveResultsChooser chooser = SingletonRegistry.getSingleton(SaveResultsChooser.class);
                chooser.setSelectedFile(new File(ClassifierIndexerService.getResultsIndex(classifier())));
                file = chooser.getSelectedFile(ClassificationResultsFrameBase.this);
                if (file != null) {
                    saveReportToFile(file);
                }
            } catch (Exception ex) {
                LoggerUtils.error(log, ex);
                JOptionPane.showMessageDialog(ClassificationResultsFrameBase.this, ex.getMessage(),
                        null, JOptionPane.ERROR_MESSAGE);
            }
        }

        @SuppressWarnings("unchecked")
        void saveReportToFile(File file) throws Exception {
            EvaluationReport evaluationReport = evaluationReportDataProviders
                    .stream()
                    .filter(p -> p.canHandle(classifier.getItem()))
                    .findFirst()
                    .map(EvaluationReportDataProvider::populateEvaluationReportData)
                    .orElse(defaultEvaluationReportDataProvider.populateEvaluationReportData());

            CallbackAction action = () -> EvaluationReportHelper.saveReport(evaluationReport, file, decimalFormat);
            LoadDialog loadDialog = new LoadDialog(ClassificationResultsFrameBase.this,
                    action, SAVE_REPORT_TITLE, false);
            ExecutorService.process(loadDialog, ClassificationResultsFrameBase.this);
        }
    }

    /**
     * Evaluation report data provider.
     *
     * @param <C> - classifier generic type
     * @param <T> - evaluation report generic type
     */
    @RequiredArgsConstructor
    private abstract class EvaluationReportDataProvider<C, T extends EvaluationReport> {

        private final Class<C> classifierClazz;

        boolean canHandle(C report) {
            return classifierClazz.isAssignableFrom(report.getClass());
        }

        T populateEvaluationReportData() {
            T report = internalPopulateReportData();
            report.setData(data);
            report.setClassifier(classifier.getItem());
            report.setEvaluation(evaluation.getItem());
            report.setStatisticsMap(createStatisticsMap());
            if (reportOptions.isIncludeRocCurves()) {
                report.setRocCurveImage(new AttachmentImage(ROC_CURVES_TEXT, rocCurvePanel.createImage()));
            }
            return report;
        }

        abstract T internalPopulateReportData();

        Map<String, String> createStatisticsMap() {
            return evaluationStatisticsModel.getResults().stream().collect(
                    Collectors.toMap(Entry::getKey, Entry::getValue, (v1, v2) -> v1, LinkedHashMap::new));
        }
    }

    /**
     * Decision tree report data provider.
     */
    private class DecisionTreeReportDataProvider
            extends EvaluationReportDataProvider<DecisionTreeClassifier, DecisionTreeReport> {

        DecisionTreeReportDataProvider() {
            super(DecisionTreeClassifier.class);
        }

        @Override
        DecisionTreeReport internalPopulateReportData() {
            DecisionTreeReport decisionTreeReport = new DecisionTreeReport();
            JScrollPane scrollPane = (JScrollPane) pane.getComponent(ATTACHMENT_TAB_INDEX);
            TreeVisualizer treeVisualizer = (TreeVisualizer) scrollPane.getViewport().getView();
            if (reportOptions.isIncludeModelAttachment()) {
                decisionTreeReport.setTreeImage(
                        new AttachmentImage(pane.getTitleAt(ATTACHMENT_TAB_INDEX), treeVisualizer.getImage()));
            }
            return decisionTreeReport;
        }
    }

    /**
     * Neural network data provider.
     */
    private class NeuralNetworkDataProvider extends EvaluationReportDataProvider<NeuralNetwork, NeuralNetworkReport> {

        NeuralNetworkDataProvider() {
            super(NeuralNetwork.class);
        }

        @Override
        NeuralNetworkReport internalPopulateReportData() {
            NeuralNetworkReport neuralNetworkReport = new NeuralNetworkReport();
            JScrollPane scrollPane = (JScrollPane) pane.getComponent(ATTACHMENT_TAB_INDEX);
            NetworkVisualizer networkVisualizer = (NetworkVisualizer) scrollPane.getViewport().getView();
            if (reportOptions.isIncludeModelAttachment()) {
                neuralNetworkReport.setNetworkImage(
                        new AttachmentImage(pane.getTitleAt(ATTACHMENT_TAB_INDEX), networkVisualizer.getImage()));
            }
            return neuralNetworkReport;
        }
    }

    /**
     * Logistic data provider.
     */
    private class LogisticDataProvider extends EvaluationReportDataProvider<Logistic, LogisticReport> {

        LogisticDataProvider() {
            super(Logistic.class);
        }

        @Override
        LogisticReport internalPopulateReportData() {
            LogisticReport logisticReport = new LogisticReport();
            if (reportOptions.isIncludeModelAttachment()) {
                JScrollPane scrollPane = (JScrollPane) pane.getComponent(ATTACHMENT_TAB_INDEX);
                LogisticCoefficientsTable logisticCoefficientsTable =
                        (LogisticCoefficientsTable) scrollPane.getViewport().getView();
                LogisticCoefficientsModel logisticCoefficientsModel =
                        new LogisticCoefficientsModel(pane.getTitleAt(ATTACHMENT_TAB_INDEX),
                                logisticCoefficientsTable.getInstances(),
                                logisticCoefficientsTable.getLogistic().coefficients());
                logisticReport.setLogisticCoefficientsModel(logisticCoefficientsModel);
            }
            return logisticReport;
        }
    }

    /**
     * Default evaluation report data provider.
     */
    private class DefaultEvaluationReportDataProvider
            extends EvaluationReportDataProvider<AbstractClassifier, EvaluationReport> {

        DefaultEvaluationReportDataProvider() {
            super(AbstractClassifier.class);
        }

        @Override
        EvaluationReport internalPopulateReportData() {
            return new EvaluationReport();
        }
    }
}
