import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

public class ColorModelPane extends VBox {

    private final Slider[] sliders;
    private final TextField[] fields;
    private final double[] minValues;
    private final double[] maxValues;
    private boolean internalUpdate = false;

    // Конструктор с единым мин/макс для всех слайдеров
    public ColorModelPane(String title, String[] labels, double min, double max) {
        this.minValues = new double[labels.length];
        this.maxValues = new double[labels.length];
        for (int i = 0; i < labels.length; i++) {
            minValues[i] = min;
            maxValues[i] = max;
        }

        sliders = new Slider[labels.length];
        fields = new TextField[labels.length];
        buildUI(title, labels);
    }

    // Конструктор с индивидуальными мин/макс
    public ColorModelPane(String title, String[] labels, double[] mins, double[] maxs) {
        if (mins.length != labels.length || maxs.length != labels.length)
            throw new IllegalArgumentException("Длины массивов мин/макс должны совпадать с количеством слайдеров");

        this.minValues = mins;
        this.maxValues = maxs;
        sliders = new Slider[labels.length];
        fields = new TextField[labels.length];
        buildUI(title, labels);
    }

    private void buildUI(String title, String[] labels) {
        Label modelLabel = new Label(title);
        modelLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 16;");

        GridPane grid = new GridPane();
        grid.setVgap(8);
        grid.setHgap(8);
        grid.setPadding(new Insets(10));

        for (int i = 0; i < labels.length; i++) {
            Label lbl = new Label(labels[i]+":");
            sliders[i] = new Slider(minValues[i], maxValues[i], (minValues[i]+maxValues[i])/2);
            fields[i] = new TextField(String.format("%.2f", sliders[i].getValue()));
            fields[i].setPrefWidth(60);

            int idx = i;
            sliders[i].valueProperty().addListener((obs, oldV, newV) -> {
                if (internalUpdate) return;
                internalUpdate = true;
                fields[idx].setText(String.format("%.2f", newV.doubleValue()));
                internalUpdate = false;
            });

            fields[i].setOnAction(e -> {
                try {
                    double val = Double.parseDouble(fields[idx].getText());
                    if (val < minValues[idx]) val = minValues[idx];
                    if (val > maxValues[idx]) val = maxValues[idx];
                    sliders[idx].setValue(val);
                } catch (NumberFormatException ignored) {}
            });

            grid.add(lbl, 0, i);
            grid.add(sliders[i], 1, i);
            grid.add(fields[i], 2, i);
        }

        this.getChildren().addAll(modelLabel, grid);
        this.setSpacing(10);
        this.setPadding(new Insets(10));
        this.setStyle("-fx-border-color: black; -fx-border-width: 1;");
        this.setAlignment(Pos.CENTER);
    }

    public double getValue(int index) {
        return sliders[index].getValue();
    }

    public void setValues(double... values) {
        internalUpdate = true;
        for (int i = 0; i < sliders.length; i++) {
            sliders[i].setValue(values[i]);
            fields[i].setText(String.format("%.2f", values[i]));
        }
        internalUpdate = false;
    }

    public void addListeners(ChangeListener<Number> listener) {
        for (Slider s : sliders) s.valueProperty().addListener(listener);
    }
}
