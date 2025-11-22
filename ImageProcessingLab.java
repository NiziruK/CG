import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.awt.image.ImagingOpException;

// Удаляем старый Enum, он больше не нужен
// enum HistogramMode { RGB, LUMINANCE } 

public class ImageProcessingLab extends JFrame {
    private BufferedImage originalImage;
    private BufferedImage processedImage;
    private JLabel originalLabel, processedLabel;
    private JComboBox<String> methodComboBox;
    private JPanel imagePanel;
    private HistogramWindow histWindow;

    public ImageProcessingLab() {
        setTitle("Image Processing Lab — Contrast, Histogram, Sharpening");
        setSize(1300, 700);
        setLayout(new BorderLayout());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // ======= IMAGE PANEL =======
        imagePanel = new JPanel(new GridLayout(1,2,10,10));
        imagePanel.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        originalLabel = new JLabel("Original Image", SwingConstants.CENTER);
        processedLabel = new JLabel("Processed Image", SwingConstants.CENTER);
        originalLabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        processedLabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        imagePanel.add(originalLabel);
        imagePanel.add(processedLabel);
        add(imagePanel, BorderLayout.CENTER);

        imagePanel.addComponentListener(new ComponentAdapter() {
            public void componentResized(ComponentEvent e) { updateImages(); }
        });

        // ======= CONTROL PANEL =======
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        JButton loadButton = new JButton("Load Image");
        JButton processButton = new JButton("Apply");
        methodComboBox = new JComboBox<>(new String[]{
            "Linear Contrast Enhancement",
            "Histogram Equalization (RGB)",
            "Histogram Equalization (HSV)",
            "Sharpening (Laplacian Filter)",
            "Sharpening (Unsharp Masking)",
            "Sharpening (High-Pass Filter)"
        });
        loadButton.setPreferredSize(new Dimension(150,35));
        processButton.setPreferredSize(new Dimension(150,35));
        methodComboBox.setPreferredSize(new Dimension(280,35));

        loadButton.addActionListener(new LoadImageListener());
        processButton.addActionListener(new ProcessImageListener());

        controlPanel.add(loadButton);
        controlPanel.add(methodComboBox);
        controlPanel.add(processButton);
        add(controlPanel, BorderLayout.SOUTH);

        // ======= HISTOGRAM WINDOW =======
        histWindow = new HistogramWindow();
        histWindow.setVisible(true);
    }

    private void updateImages() {
        if (originalImage != null) {
            originalLabel.setIcon(getScaledIcon(originalImage));
            originalLabel.setText(null);
        } else {
            originalLabel.setText("Original Image");
        }
        if (processedImage != null) {
            processedLabel.setIcon(getScaledIcon(processedImage));
            processedLabel.setText(null);
        } else {
            processedLabel.setText("Processed Image");
        }
    }

    private ImageIcon getScaledIcon(BufferedImage img) {
        int w = imagePanel.getWidth()/2 - 20;
        int h = imagePanel.getHeight() - 20;
        double scale = Math.min((double)w/img.getWidth(), (double)h/img.getHeight());
        // Добавлена проверка scale > 0.001 для предотвращения ошибки при очень малом размере
        if (scale <= 0.001) return new ImageIcon(img); 
        Image scaled = img.getScaledInstance((int)(img.getWidth()*scale),(int)(img.getHeight()*scale),Image.SCALE_SMOOTH);
        return new ImageIcon(scaled);
    }

    // ==================== LOAD IMAGE ====================
    private class LoadImageListener implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new FileNameExtensionFilter("Images","jpg","jpeg","png","bmp"));
            if(fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION){
                try {
                    File file = fc.getSelectedFile();
                    BufferedImage temp = ImageIO.read(file);
                    
                    if (temp == null) {
                         JOptionPane.showMessageDialog(null,"Error: Could not read image file.");
                         return;
                    }
                    
                    // Преобразуем в TYPE_INT_RGB для стандартизации (убирает прозрачность)
                    BufferedImage rgbImage = new BufferedImage(temp.getWidth(), temp.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = rgbImage.createGraphics();
                    g.drawImage(temp,0,0,null);
                    g.dispose();
                    
                    originalImage = rgbImage;
                    processedImage = null; // Сброс обработанного изображения
                    updateImages();
                    updateHistogramWindow();
                } catch (Exception ex){
                    JOptionPane.showMessageDialog(null,"Error loading image:\n"+ex.getMessage());
                }
            }
        }
    }

    // ==================== PROCESS IMAGE ====================
    private class ProcessImageListener implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            if(originalImage==null){ JOptionPane.showMessageDialog(null,"Load image first!"); return; }

            String method = (String)methodComboBox.getSelectedItem();
            
            // Создаем копию, чтобы избежать модификации originalImage при свертке
            BufferedImage imgCopy = new BufferedImage(originalImage.getWidth(), originalImage.getHeight(), originalImage.getType());
            Graphics2D g = imgCopy.createGraphics();
            g.drawImage(originalImage, 0, 0, null);
            g.dispose();

            try {
                switch(method){
                    case "Linear Contrast Enhancement": processedImage = applyLinearContrast(imgCopy); break;
                    case "Histogram Equalization (RGB)": processedImage = applyHistogramEqualizationRGB(imgCopy); break;
                    case "Histogram Equalization (HSV)": processedImage = applyHistogramEqualizationHSV(imgCopy); break;
                    case "Sharpening (Laplacian Filter)": processedImage = applyLaplacianSharpening(imgCopy); break;
                    case "Sharpening (Unsharp Masking)": processedImage = applyUnsharpMasking(imgCopy); break;
                    case "Sharpening (High-Pass Filter)": processedImage = applyHighPassSharpening(imgCopy); break;
                    default: processedImage = null;
                }
            } catch (ImagingOpException ex) {
                 JOptionPane.showMessageDialog(null,"Error applying filter (Convolution error):\n"+ex.getMessage());
                 processedImage = imgCopy; // Оставляем копию, если фильтр не сработал
            } catch (Exception ex) {
                 JOptionPane.showMessageDialog(null,"Processing error:\n"+ex.getMessage());
                 processedImage = imgCopy;
            }

            updateImages();
            updateHistogramWindow();
        }
    }

    // ==================== HISTOGRAM UPDATE ====================
    private void updateHistogramWindow() {
        if(originalImage==null) return;
        // Всегда строим 4 гистограммы для каждого изображения
        histWindow.updateHistograms(originalImage, processedImage);
    }

    // ==================== IMAGE PROCESSING METHODS ====================
    
    // Линейное контрастирование (ИСПРАВЛЕНО: обработка нулевого диапазона, убран +1)
    private BufferedImage applyLinearContrast(BufferedImage img){
        int w = img.getWidth(), h = img.getHeight();
        BufferedImage out = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        int rMin=255,gMin=255,bMin=255,rMax=0,gMax=0,bMax=0;
        
        // 1. Поиск min/max для каждого канала
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            Color c=new Color(img.getRGB(x,y));
            int r=c.getRed(),g=c.getGreen(),b=c.getBlue();
            if(r<rMin) rMin=r; if(g<gMin) gMin=g; if(b<bMin) bMin=b;
            if(r>rMax) rMax=r; if(g>gMax) gMax=g; if(b>bMax) bMax=b;
        }
        
        // 2. Вычисление диапазонов. Если диапазон 0, используем 1 для деления.
        int rRange = rMax - rMin; if(rRange==0) rRange=1; 
        int gRange = gMax - gMin; if(gRange==0) gRange=1;
        int bRange = bMax - bMin; if(bRange==0) bRange=1;
        
        // 3. Преобразование
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            Color c=new Color(img.getRGB(x,y));
            int r=(c.getRed()-rMin)*255/rRange;
            int g=(c.getGreen()-gMin)*255/gRange;
            int b=(c.getBlue()-bMin)*255/bRange;
            out.setRGB(x,y,new Color(clamp(r),clamp(g),clamp(b)).getRGB());
        }
        return out;
    }

    // Эквализация RGB (ИСПРАВЛЕНО: Улучшена точность с помощью 255.0)
    private BufferedImage applyHistogramEqualizationRGB(BufferedImage img){
        int w=img.getWidth(),h=img.getHeight();
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        int[] rh=new int[256],gh=new int[256],bh=new int[256];
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            Color c=new Color(img.getRGB(x,y));
            rh[c.getRed()]++; gh[c.getGreen()]++; bh[c.getBlue()]++;
        }
        int[] rcdf=buildCDF(rh),gcdf=buildCDF(gh),bcdf=buildCDF(bh);
        int total=w*h;
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            Color c=new Color(img.getRGB(x,y));
            // Использование 255.0 для float-деления
            int r=(int)(rcdf[c.getRed()]*255.0/total); 
            int g=(int)(gcdf[c.getGreen()]*255.0/total);
            int b=(int)(bcdf[c.getBlue()]*255.0/total);
            out.setRGB(x,y,new Color(clamp(r),clamp(g),clamp(b)).getRGB());
        }
        return out;
    }

    // Эквализация HSV (только яркость)
    private BufferedImage applyHistogramEqualizationHSV(BufferedImage img){
        int w=img.getWidth(),h=img.getHeight();
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        int[] hist=new int[256];
        int total=w*h;
        if (total == 0) return img; // Защита от пустого изображения

        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            Color c=new Color(img.getRGB(x,y));
            float[] hsv=Color.RGBtoHSB(c.getRed(),c.getGreen(),c.getBlue(),null);
            // V-канал в диапазоне [0.0, 1.0]. Преобразуем в [0, 255] и clamp.
            int v=clamp((int)Math.round(hsv[2]*255.0)); 
            hist[v]++;
        }
        int[] cdf=buildCDF(hist); 

        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            Color c=new Color(img.getRGB(x,y));
            float[] hsv=Color.RGBtoHSB(c.getRed(),c.getGreen(),c.getBlue(),null);
            
            int v=clamp((int)Math.round(hsv[2]*255.0));
            
            // Новое значение V в диапазоне [0.0, 1.0]
            hsv[2]=cdf[v]/(float)total; 
            
            out.setRGB(x,y,Color.HSBtoRGB(hsv[0],hsv[1],hsv[2]));
        }
        return out;
    }

    private int[] buildCDF(int[] hist){ int[] cdf=new int[256]; cdf[0]=hist[0]; for(int i=1;i<256;i++) cdf[i]=cdf[i-1]+hist[i]; return cdf; }

    // ======= Sharpening (оставляем как есть) =======
    private BufferedImage applyLaplacianSharpening(BufferedImage img){ return convolve(img,new float[]{0,-1,0,-1,5,-1,0,-1,0}); }
    
    private BufferedImage applyUnsharpMasking(BufferedImage img){
        float[] gauss={1/16f,2/16f,1/16f,2/16f,4/16f,2/16f,1/16f,2/16f,1/16f};
        BufferedImage blurred=convolve(img,gauss);
        BufferedImage out=new BufferedImage(img.getWidth(),img.getHeight(),BufferedImage.TYPE_INT_RGB);
        float A=1.5f;
        
        for(int y=0;y<img.getHeight();y++) for(int x=0;x<img.getWidth();x++){
            Color o=new Color(img.getRGB(x,y));
            Color b=new Color(blurred.getRGB(x,y));
            
            // Вычисление маски: M = Original - Blurred
            // Усиленное изображение: Sharpened = Original + A * M
            int r=clamp((int)(o.getRed()+A*(o.getRed()-b.getRed())));
            int g=clamp((int)(o.getGreen()+A*(o.getGreen()-b.getGreen())));
            int b2=clamp((int)(o.getBlue()+A*(o.getBlue()-b.getBlue())));
            out.setRGB(x,y,new Color(r,g,b2).getRGB());
        }
        return out;
    }
    
    private BufferedImage applyHighPassSharpening(BufferedImage img){
    // Ядро для повышения резкости (High-Pass Sharpening)
    // Сумма весов = 1, поэтому общая яркость не меняется.
    float center = 17.0f / 9.0f; // 1 + 8/9
    return convolve(img, new float[]{
        -1/9f, -1/9f, -1/9f, 
        -1/9f, center, -1/9f, 
        -1/9f, -1/9f, -1/9f
    }); 
}
    private BufferedImage convolve(BufferedImage img,float[] kernel){ 
        // ConvolveOp.EDGE_NO_OP для пропуска обработки краев
        return new ConvolveOp(new Kernel(3,3,kernel), ConvolveOp.EDGE_NO_OP, null).filter(img,null); 
    }
    
    private int clamp(int v){ return Math.max(0,Math.min(255,v)); }

    public static void main(String[] args){
        // Устанавливаем системный Look and Feel
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } 
        catch (Exception e) {/*ignore*/} 
        
        SwingUtilities.invokeLater(()->new ImageProcessingLab().setVisible(true));
    }

    // =========================================================
    // ======== УЛУЧШЕННЫЕ КЛАССЫ ГИСТОГРАММЫ (4 ГРАФИКА) ========
    // =========================================================
    
    class HistogramWindow extends JFrame {
        // Вводим две панели-контейнера для лучшей организации
        HistogramContainerPanel originalContainer = new HistogramContainerPanel("Original Image Histograms");
        HistogramContainerPanel processedContainer = new HistogramContainerPanel("Processed Image Histograms");

        public HistogramWindow() {
            setTitle("Detailed Histograms (R, G, B, Luminance)");
            // Увеличим окно, чтобы уместить 8 графиков
            setSize(1200, 800); 
            setLayout(new GridLayout(1, 2));
            add(originalContainer);
            add(processedContainer);
            setLocationRelativeTo(null);
            setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE); // Скрывать при закрытии, но не выходить из программы
        }

        public void updateHistograms(BufferedImage orig, BufferedImage proc) {
            originalContainer.update(orig);
            processedContainer.update(proc);
        }
    }

    // Класс-контейнер для одной стороны (Original или Processed)
    class HistogramContainerPanel extends JPanel {
        private HistogramPanel rPanel = new HistogramPanel(Color.RED, "Red (R)");
        private HistogramPanel gPanel = new HistogramPanel(Color.GREEN, "Green (G)");
        private HistogramPanel bPanel = new HistogramPanel(Color.BLUE, "Blue (B)");
        private HistogramPanel lPanel = new HistogramPanel(Color.DARK_GRAY, "Luminance (L)");

        public HistogramContainerPanel(String title) {
            setLayout(new BorderLayout());
            setBorder(BorderFactory.createTitledBorder(title));

            // Сетка 2x2 для 4 гистограмм
            JPanel gridPanel = new JPanel(new GridLayout(2, 2, 5, 5)); // Добавляем небольшие отступы
            gridPanel.add(rPanel);
            gridPanel.add(gPanel);
            gridPanel.add(bPanel);
            gridPanel.add(lPanel);
            add(gridPanel, BorderLayout.CENTER);
        }

        public void update(BufferedImage img) {
            if (img == null) {
                // Очистка гистограмм
                rPanel.setHistogram(new int[256]);
                gPanel.setHistogram(new int[256]);
                bPanel.setHistogram(new int[256]);
                lPanel.setHistogram(new int[256]);
                return;
            }

            int[] rh = new int[256];
            int[] gh = new int[256];
            int[] bh = new int[256];
            int[] lh = new int[256]; // Luminance Hist

            for(int y=0;y<img.getHeight();y++){
                for(int x=0;x<img.getWidth();x++){
                    Color c=new Color(img.getRGB(x,y));
                    
                    // 1. RGB Channels
                    rh[c.getRed()]++;
                    gh[c.getGreen()]++;
                    bh[c.getBlue()]++;
                    
                    // 2. Luminance Channel (Среднее арифметическое)
                    int v=(int)Math.round((c.getRed()+c.getGreen()+c.getBlue())/3.0);
                    // Clamp не нужен, т.к. R, G, B в [0, 255]
                    lh[v]++;
                }
            }
            rPanel.setHistogram(rh);
            gPanel.setHistogram(gh);
            bPanel.setHistogram(bh);
            lPanel.setHistogram(lh);
        }
    }

    class HistogramPanel extends JPanel {
        private int[] hist = new int[256];
        private Color color;
        private String title;

        public HistogramPanel(Color c, String t) {
            this.color = c;
            this.title = t;
            setBorder(BorderFactory.createTitledBorder(t));
        }

        public void setHistogram(int[] newHist) {
            this.hist = newHist;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g){
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D)g;
            
            // Защита от нулевого размера
            if (getWidth() <= 20 || getHeight() <= 20) return;

            int w = getWidth(), h = getHeight();
            int padding = 5; // Уменьшим отступ
            int plotW = w - 2 * padding;
            int plotH = h - 2 * padding;
            
            int max = 0;
            
            if(hist.length < 256) return; 

            // 1. Находим максимальное значение
            for(int i=0;i<256;i++) max = Math.max(max, hist[i]);
            
            // 2. Фон и рамка
            g2.setColor(Color.WHITE);
            g2.fillRect(0,0,w,h);
            g2.setColor(Color.LIGHT_GRAY);
            g2.drawRect(padding, padding, plotW, plotH);
            
            if(max == 0) return; // Если гистограмма пуста

            // 3. Отрисовка гистограммы
            g2.setColor(this.color); 
            // Используем толщину линии 1.0, так как места меньше
            g2.setStroke(new BasicStroke(1.0f)); 
            
            for(int i=0;i<256;i++){
                // x-координата: заполняем всю ширину plotW
                int x = padding + i*plotW/256; 
                int valH = hist[i]*plotH/max; // Высота значения
                
                // Рисуем линию от нижней границы (plotH + padding)
                g2.drawLine(x, plotH+padding, x, plotH+padding-valH);
            }
        }
    }
}