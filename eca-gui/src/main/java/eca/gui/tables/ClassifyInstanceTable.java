package eca.gui.tables;

import eca.config.ConfigurationService;
import eca.gui.GuiUtils;
import eca.gui.tables.models.ClassifyInstanceTableModel;
import eca.gui.text.DoubleDocument;
import eca.gui.text.LengthDocument;
import eca.report.ReportGenerator;
import eca.statistics.AttributeStatistics;
import eca.text.NumericFormatFactory;
import org.apache.commons.lang3.StringUtils;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;

import javax.swing.*;
import javax.swing.event.CellEditorListener;
import javax.swing.event.ChangeEvent;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Enumeration;
import java.util.Optional;
import java.util.Random;

import static eca.gui.service.ValidationService.isNumericOverflow;
import static eca.gui.service.ValidationService.parseDate;

/**
 * Instances classification table.
 *
 * @author Roman Batygin
 */
public class ClassifyInstanceTable extends JDataTableBase {

    private static final ConfigurationService CONFIG_SERVICE = ConfigurationService.getApplicationConfigService();

    private static final int DOUBLE_FIELD_LENGTH = 12;
    private static final int MAX_FIELD_LENGTH = 255;
    private static final int ROW_HEIGHT = 18;

    private static final int NUMERATOR_COLUMN_WIDTH = 50;

    private static final String ATTR_VALUE_NOT_SPECIFIED_ERROR_FORMAT = "Не задано значение атрибута '%s'";
    private static final String INVALID_ATTR_VALUE_ERROR_FORMAT = "Недопустимое значение атрибута '%s'";
    private static final String DATE_ATTR_FORMAT = "Дата в формате: %s";

    private final DecimalFormat decimalFormat = NumericFormatFactory.getInstance();
    private final AttributeStatistics attributeStatistics;
    private final Random random = new Random();

    public ClassifyInstanceTable(Instances data, int digits) {
        super(new ClassifyInstanceTableModel(data));
        decimalFormat.setMaximumFractionDigits(digits);
        attributeStatistics = new AttributeStatistics(data, decimalFormat);

        TableColumn column = this.getColumnModel().getColumn(ClassifyInstanceTableModel.INPUT_TEXT_COLUMN_INDEX);
        this.getColumnModel().getColumn(ClassifyInstanceTableModel.NUMERATOR_COLUMN_INDEX)
                .setPreferredWidth(NUMERATOR_COLUMN_WIDTH);
        this.getColumnModel().getColumn(ClassifyInstanceTableModel.NUMERATOR_COLUMN_INDEX)
                .setMaxWidth(NUMERATOR_COLUMN_WIDTH);
        this.getColumnModel().getColumn(ClassifyInstanceTableModel.NUMERATOR_COLUMN_INDEX)
                .setMinWidth(NUMERATOR_COLUMN_WIDTH);

        column.setCellEditor(new AttributeCellEditor());

        this.getColumnModel().getColumn(ClassifyInstanceTableModel.ATTRIBUTE_INFO_COLUMN_INDEX)
                .setCellRenderer(new AttributeStatisticsRenderer());
        this.setRowHeight(ROW_HEIGHT);
        this.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        this.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent evt) {
                if (!isEditing()) {
                    Point p = new Point(evt.getX(), evt.getY());
                    int i = rowAtPoint(p);
                    int j = columnAtPoint(p);
                    changeSelection(i, j, false, false);
                }
            }
        });
        this.setAutoResizeOff(false);
    }

    public AttributeStatistics getAttributeStatistics() {
        return attributeStatistics;
    }

    public DecimalFormat getDecimalFormat() {
        return decimalFormat;
    }

    public Instances data() {
        return getClassifyInstanceTableModel().data();
    }

    public Instance buildInstance() {
        Object[] vector = getClassifyInstanceTableModel().values();
        Instances data = data();
        Enumeration<Attribute> attributeEnumeration = data.enumerateAttributes();
        Instance instance = new DenseInstance(data.numAttributes());
        instance.setDataset(data);
        while (attributeEnumeration.hasMoreElements()) {
            Attribute attribute = attributeEnumeration.nextElement();
            String strValue = (String) vector[attribute.index()];
            try {
                if (StringUtils.isEmpty(strValue)) {
                    throw new IllegalArgumentException(
                            String.format(ATTR_VALUE_NOT_SPECIFIED_ERROR_FORMAT, attribute.name()));
                }
                if (attribute.isDate()) {
                    instance.setValue(attribute, parseDate(attribute.name(), strValue, attribute.index()).getTime());
                } else if (attribute.isNominal()) {
                    if (attribute.indexOfValue(strValue) == -1) {
                        throw new IllegalArgumentException(
                                String.format(INVALID_ATTR_VALUE_ERROR_FORMAT, attribute.name()));
                    }
                    instance.setValue(attribute, strValue);
                } else {
                    double value = decimalFormat.parse(strValue).doubleValue();
                    if (attribute.isNumeric()) {
                        isNumericOverflow(attribute.name(), strValue, attribute.index());
                    }
                    instance.setValue(attribute, value);
                }
            } catch (Exception ex) {
                int row = attribute.index() > data.classIndex() ? attribute.index() - 1 : attribute.index();
                changeSelection(row, ClassifyInstanceTableModel.INPUT_TEXT_COLUMN_INDEX, false, false);
                throw new IllegalArgumentException(ex.getMessage());
            }
        }
        return instance;
    }

    public void reset() {
        for (int i = 0; i < this.getRowCount(); i++) {
            this.setValueAt(null, i, ClassifyInstanceTableModel.INPUT_TEXT_COLUMN_INDEX);
        }
    }

    public ClassifyInstanceTableModel getClassifyInstanceTableModel() {
        return (ClassifyInstanceTableModel) this.getModel();
    }

    private static final int DAYS_IN_YEAR = 365;
    private static final long MS_IN_DAY = 24L * 60 * 60 * 1000;
    private static final double MAX_RANDOM_NUMBER = 100.0;

    public void fillRandomInstance() {
        if (this.isEditing()) {
            this.getCellEditor().stopCellEditing();
        }
        Instances data = data();
        SimpleDateFormat dateFormat = new SimpleDateFormat(
                CONFIG_SERVICE.getApplicationConfig().getDateFormat());
        if (data.numInstances() > 0) {
            Instance randomInstance = data.instance(random.nextInt(data.numInstances()));
            for (int row = 0; row < this.getRowCount(); row++) {
                int attrIndex = row >= data.classIndex() ? row + 1 : row;
                Attribute attribute = data.attribute(attrIndex);
                String formattedValue = formatInstanceValue(randomInstance, attribute, dateFormat);
                this.setValueAt(formattedValue, row, ClassifyInstanceTableModel.INPUT_TEXT_COLUMN_INDEX);
            }
        } else {
            for (int row = 0; row < this.getRowCount(); row++) {
                int attrIndex = row >= data.classIndex() ? row + 1 : row;
                Attribute attribute = data.attribute(attrIndex);
                String generatedValue = generateRandomMetadataValue(attribute, dateFormat, random);
                this.setValueAt(generatedValue, row, ClassifyInstanceTableModel.INPUT_TEXT_COLUMN_INDEX);
            }
        }
    }

    private String formatInstanceValue(Instance instance, Attribute attribute, SimpleDateFormat dateFormat) {
        if (instance.isMissing(attribute)) {
            return null;
        }
        if (attribute.isNominal()) {
            return instance.stringValue(attribute);
        }
        if (attribute.isDate()) {
            return dateFormat.format(new Date((long) instance.value(attribute)));
        }
        return decimalFormat.format(instance.value(attribute));
    }

    private String generateRandomMetadataValue(Attribute attribute, SimpleDateFormat dateFormat, Random random) {
        if (attribute.isNominal()) {
            return attribute.numValues() > 0
                    ? attribute.value(random.nextInt(attribute.numValues()))
                    : null;
        }
        if (attribute.isDate()) {
            long randomOffset = (long) (random.nextDouble() * DAYS_IN_YEAR * MS_IN_DAY);
            return dateFormat.format(new Date(System.currentTimeMillis() - randomOffset));
        }
        double randomValue = random.nextDouble() * MAX_RANDOM_NUMBER;
        return decimalFormat.format(randomValue);
    }

    /**
     * Attribute statistics renderer.
     */
    private class AttributeStatisticsRenderer extends JTextField
            implements TableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            Instances data = getClassifyInstanceTableModel().data();
            int i = row >= data.classIndex() ? row + 1 : row;
            GuiUtils.updateForegroundAndBackGround(this, table, isSelected);
            this.setToolTipText(ReportGenerator.getAttributeStatisticsAsHtml(data.attribute(i),
                    attributeStatistics));
            this.setText(Optional.ofNullable(value).map(Object::toString).orElse(null));
            this.setBorder(null);
            this.setFont(ClassifyInstanceTable.this.getTableHeader().getFont());
            return this;
        }
    }

    /**
     * Attribute cell editor supporting text fields and nominal combo boxes.
     */
    private class AttributeCellEditor extends AbstractCellEditor implements TableCellEditor {

        private final DefaultCellEditor textEditor;
        private final DefaultCellEditor comboEditor;
        private DefaultCellEditor activeEditor;

        public AttributeCellEditor() {
            CellEditorListener listener = new CellEditorListener() {
                @Override
                public void editingStopped(ChangeEvent e) {
                    fireEditingStopped();
                }

                @Override
                public void editingCanceled(ChangeEvent e) {
                    fireEditingCanceled();
                }
            };

            JTextField textField = new JTextField(DOUBLE_FIELD_LENGTH);
            this.textEditor = new DefaultCellEditor(textField);
            this.textEditor.addCellEditorListener(listener);

            JComboBox<String> comboBox = new JComboBox<>();
            comboBox.setFont(ClassifyInstanceTable.this.getFont());
            this.comboEditor = new DefaultCellEditor(comboBox);
            this.comboEditor.addCellEditorListener(listener);
        }

        @Override
        @SuppressWarnings("unchecked")
        public Component getTableCellEditorComponent(JTable table, Object value,
                                                     boolean isSelected, int row, int column) {
            Instances data = getClassifyInstanceTableModel().data();
            int i = row >= data.classIndex() ? row + 1 : row;
            Attribute attribute = data.attribute(i);

            if (attribute.isNominal()) {
                JComboBox<String> comboBox = (JComboBox<String>) comboEditor.getComponent();
                DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
                Enumeration<Object> values = attribute.enumerateValues();
                while (values.hasMoreElements()) {
                    model.addElement(values.nextElement().toString());
                }
                comboBox.setModel(model);
                activeEditor = comboEditor;
                Component component = activeEditor.getTableCellEditorComponent(table, value, isSelected, row, column);
                if (value == null && model.getSize() > 0) {
                    comboBox.setSelectedIndex(0);
                }
                SwingUtilities.invokeLater(() -> {
                    if (comboBox.isShowing()) {
                        comboBox.requestFocusInWindow();
                        comboBox.showPopup();
                    }
                });
                return component;
            } else {
                JTextField textField = (JTextField) textEditor.getComponent();
                if (attribute.isDate()) {
                    textField.setDocument(new LengthDocument(MAX_FIELD_LENGTH));
                    textField.setToolTipText(String.format(DATE_ATTR_FORMAT,
                                    CONFIG_SERVICE.getApplicationConfig().getDateFormat()));
                } else {
                    textField.setDocument(new DoubleDocument(MAX_FIELD_LENGTH));
                    textField.setToolTipText(null);
                }
                activeEditor = textEditor;
                return activeEditor.getTableCellEditorComponent(table, value, isSelected, row, column);
            }
        }

        @Override
        public Object getCellEditorValue() {
            return activeEditor != null ? activeEditor.getCellEditorValue() : null;
        }

        @Override
        public boolean stopCellEditing() {
            return activeEditor == null || activeEditor.stopCellEditing();
        }

        @Override
        public void cancelCellEditing() {
            if (activeEditor != null) {
                activeEditor.cancelCellEditing();
            }
        }
    }
}
