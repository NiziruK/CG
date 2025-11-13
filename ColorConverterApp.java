import javafx.application.Application;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.ColorPicker;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

public class ColorConverterApp extends Application {

    private boolean updating = false;

    public static void main(String[] args) {
        launch();
    }

    @Override
    public void start(Stage stage) {
        VBox root = new VBox(15);
        root.setPadding(new Insets(20));
        root.setAlignment(Pos.CENTER);

        // Панель с текущим цветом
        Pane colorDisplay = new Pane();
        colorDisplay.setPrefSize(150, 100);
        colorDisplay.setStyle("-fx-border-color: black;");

        // ColorPicker
        ColorPicker colorPicker = new ColorPicker();
        colorPicker.setMaxWidth(150);

        // RGB
        ColorModelPane rgbPane = new ColorModelPane("RGB", new String[]{"R", "G", "B"}, 0, 255);
        // CMYK
        ColorModelPane cmykPane = new ColorModelPane("CMYK", new String[]{"C", "M", "Y", "K"}, 0, 100);
        // HLS
        ColorModelPane hlsPane = new ColorModelPane("HLS", new String[]{"H", "L", "S"},
                new double[]{0,0,0}, new double[]{360,1,1});

        // Слушатели с указанием источника
        rgbPane.addListeners((obs, oldVal, newVal) -> updateAll(colorDisplay, colorPicker, rgbPane, cmykPane, hlsPane, rgbPane));
        cmykPane.addListeners((obs, oldVal, newVal) -> updateAll(colorDisplay, colorPicker, rgbPane, cmykPane, hlsPane, cmykPane));
        hlsPane.addListeners((obs, oldVal, newVal) -> updateAll(colorDisplay, colorPicker, rgbPane, cmykPane, hlsPane, hlsPane));

        // ColorPicker listener
        colorPicker.setOnAction(e -> {
            Color c = colorPicker.getValue();
            rgbPane.setValues(c.getRed()*255, c.getGreen()*255, c.getBlue()*255);
            updateAll(colorDisplay, colorPicker, rgbPane, cmykPane, hlsPane, rgbPane);
        });

        root.getChildren().addAll(rgbPane, cmykPane, hlsPane, colorPicker, colorDisplay);

        stage.setScene(new Scene(root, 600, 700));
        stage.setTitle("Цветовые модели: CMYK - RGB - HLS с ColorPicker");
        stage.show();

        // Инициализация стартового цвета
        updateAll(colorDisplay, colorPicker, rgbPane, cmykPane, hlsPane, rgbPane);
    }

    // --- Исправленная функция синхронизации ---
    private void updateAll(Pane colorDisplay, ColorPicker colorPicker,
                           ColorModelPane rgbPane, ColorModelPane cmykPane,
                           ColorModelPane hlsPane, ColorModelPane source) {
        if (updating) return;
        updating = true;

        double r=0, g=0, b=0;

        if (source == rgbPane) {
            r = rgbPane.getValue(0)/255.0;
            g = rgbPane.getValue(1)/255.0;
            b = rgbPane.getValue(2)/255.0;
        } else if (source == cmykPane) {
            double[] cmyk = new double[]{
                    cmykPane.getValue(0)/100,
                    cmykPane.getValue(1)/100,
                    cmykPane.getValue(2)/100,
                    cmykPane.getValue(3)/100
            };
            double[] rgb = cmykToRgb(cmyk);
            r = rgb[0]; g = rgb[1]; b = rgb[2];
        } else if (source == hlsPane) {
            double[] hls = new double[]{
                    hlsPane.getValue(0),
                    hlsPane.getValue(1),
                    hlsPane.getValue(2)
            };
            double[] rgb = hlsToRgb(hls);
            r = rgb[0]; g = rgb[1]; b = rgb[2];
        }

        Color fxColor = Color.color(r,g,b);
        colorDisplay.setBackground(new Background(new BackgroundFill(fxColor, CornerRadii.EMPTY, Insets.EMPTY)));
        colorPicker.setValue(fxColor);

        // Обновляем только **другие модели**, источник не трогаем
        if (source != rgbPane) rgbPane.setValues(r*255, g*255, b*255);
        if (source != cmykPane) {
            double[] cmyk = rgbToCmyk(r,g,b);
            cmykPane.setValues(cmyk[0]*100, cmyk[1]*100, cmyk[2]*100, cmyk[3]*100);
        }
        if (source != hlsPane) {
            double[] hls = rgbToHls(r,g,b);
            hlsPane.setValues(hls[0], hls[1], hls[2]);
        }

        updating = false;
    }

    // --- Конвертации ---
    private double[] rgbToCmyk(double r, double g, double b) {
        double k = 1 - Math.max(r, Math.max(g, b));
        double c = (1 - r - k) / (1 - k + 1e-9);
        double m = (1 - g - k) / (1 - k + 1e-9);
        double y = (1 - b - k) / (1 - k + 1e-9);
        return new double[]{c,m,y,k};
    }

    private double[] cmykToRgb(double[] cmyk) {
        double c = cmyk[0], m = cmyk[1], y = cmyk[2], k = cmyk[3];
        double r = (1 - c) * (1 - k);
        double g = (1 - m) * (1 - k);
        double b = (1 - y) * (1 - k);
        return new double[]{r,g,b};
    }

    private double[] rgbToHls(double r, double g, double b) {
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double h=0,l,s;
        l = (max+min)/2;

        if (max==min) s=0;
        else {
            double d = max-min;
            s = l>0.5 ? d/(2-max-min) : d/(max+min);
            if (max==r) h = (g-b)/d + (g<b?6:0);
            else if(max==g) h = (b-r)/d +2;
            else h = (r-g)/d +4;
            h *=60;
        }
        return new double[]{h,l,s};
    }

    private double[] hlsToRgb(double[] hls) {
        double h = hls[0], l = hls[1], s = hls[2];
        double r,g,b;

        if (s==0) r=g=b=l;
        else {
            double q = l<0.5 ? l*(1+s) : l+s-l*s;
            double p = 2*l-q;
            double hk = h/360.0;
            double[] t = {hk+1.0/3,hk,hk-1.0/3};
            double[] rgbTmp = new double[3];

            for(int i=0;i<3;i++){
                if(t[i]<0) t[i]+=1;
                if(t[i]>1) t[i]-=1;
                if(t[i]<1.0/6) rgbTmp[i]=p+(q-p)*6*t[i];
                else if(t[i]<1.0/2) rgbTmp[i]=q;
                else if(t[i]<2.0/3) rgbTmp[i]=p+(q-p)*(2.0/3-t[i])*6;
                else rgbTmp[i]=p;
            }
            r=rgbTmp[0]; g=rgbTmp[1]; b=rgbTmp[2];
        }
        return new double[]{r,g,b};
    }
}
