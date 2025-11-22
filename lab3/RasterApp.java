import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Лабораторная работа 3: Растровые алгоритмы (Пошаговая отрисовка)
 * Эквивалент Python/GTK/Cairo на Java/Swing.
 */
public class RasterApp extends JFrame {
    private static final Logger LOGGER = Logger.getLogger("RasterApp");

    // --- Параметры канваса ---
    private int CANVAS_WIDTH = 50;
    private int CANVAS_HEIGHT = 50;
    private int pixelScale = 9;
    private double stepDelay = 0.005;

    // --- Состояние отрисовки ---
    private final Queue<DrawingTask> drawingTasks = new LinkedList<>();
    private Timer drawTimer;
    private boolean isRealLineActive = false;

    // --- GUI компоненты ---
    private CanvasPanel drawingArea;
    private JTextField x1Entry, y1Entry, x2Entry, y2Entry;
    private JTextField cxEntry, cyEntry, radiusEntry;
    private JTextField widthEntry, heightEntry;
    private JSpinner scaleSpin, delaySpin;
    private JCheckBox checkSequential, checkDDA, checkBresenham, checkCircle, checkAntialiased;
    private JButton buttonDrawReal;

    // --- Цвета (BGR для BufferedImage, как в Python-коде, но будем использовать RGB для удобства в Swing) ---
    // В Java Swing цвета: R, G, B (0-255). В Python-коде использовались BGR (0, 0, 100) - Красный.
    private static final Color RED_COLOR = new Color(100, 0, 0);      // Пошаговый
    private static final Color GREEN_COLOR = new Color(0, 100, 0);    // DDA
    private static final Color BLUE_COLOR = new Color(0, 0, 100);     // Bresenham Line
    private static final Color PURPLE_COLOR = new Color(100, 0, 100); // Bresenham Circle
    private static final Color BLACK_COLOR = new Color(0, 0, 0);      // Antialiased

    // -----------------------------------------------------------------------------------------------------------------
    // Внутренний класс для хранения информации о задаче отрисовки
    private static class DrawingTask {
        public Iterator<Point> generator;
        public Color color;
        public int alpha; // 0-255

        public DrawingTask(Iterator<Point> generator, Color color, int alpha) {
            this.generator = generator;
            this.color = color;
            this.alpha = alpha;
        }
    }

    // Внутренний класс для координат, который может также нести информацию об альфа-канале
    private static class Point {
        int x, y;
        int alphaCustom = -1; // Используется только для сглаживания

        public Point(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public Point(int x, int y, int alphaCustom) {
            this.x = x;
            this.y = y;
            this.alphaCustom = alphaCustom;
        }
    }
    // -----------------------------------------------------------------------------------------------------------------


    // --- Конструктор ---
    public RasterApp() {
        super("Лабораторная работа 3: Растровые алгоритмы (Пошаговая отрисовка)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        
        // Отключаем логгирование, если нужно, хотя в Java это не так критично, как в Python/Gtk
        LOGGER.setLevel(Level.INFO); 

        initializeCanvas();
        initUI();
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void initializeCanvas() {
        // Инициализируем панель для отрисовки с начальными размерами
        drawingArea = new CanvasPanel(CANVAS_WIDTH, CANVAS_HEIGHT, pixelScale);
        drawingArea.setPreferredSize(new Dimension(500, 500));
        clearCanvas();
    }

    private void initUI() {
        JPanel contentPane = new JPanel();
        contentPane.setLayout(new BoxLayout(contentPane, BoxLayout.Y_AXIS));
        setContentPane(contentPane);

        contentPane.add(drawingArea);
        
        // Создание панели управления
        JPanel controlPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int row = 0;
        
        // Координаты X1, Y1
        gbc.gridx = 0; gbc.gridy = row; controlPanel.add(new JLabel("X1:"), gbc);
        x1Entry = new JTextField("5", 5); gbc.gridx = 1; controlPanel.add(x1Entry, gbc);
        gbc.gridx = 2; controlPanel.add(new JLabel("Y1:"), gbc);
        y1Entry = new JTextField("45", 5); gbc.gridx = 3; controlPanel.add(y1Entry, gbc);
        row++;

        // Координаты X2, Y2
        gbc.gridx = 0; gbc.gridy = row; controlPanel.add(new JLabel("X2:"), gbc);
        x2Entry = new JTextField("20", 5); gbc.gridx = 1; controlPanel.add(x2Entry, gbc);
        gbc.gridx = 2; gbc.gridy = row; controlPanel.add(new JLabel("Y2:"), gbc);
        y2Entry = new JTextField("15", 5); gbc.gridx = 3; controlPanel.add(y2Entry, gbc);
        row++;
        
        // Центр X, Y
        gbc.gridx = 0; gbc.gridy = row; controlPanel.add(new JLabel("Центр X:"), gbc);
        cxEntry = new JTextField("25", 5); gbc.gridx = 1; controlPanel.add(cxEntry, gbc);
        gbc.gridx = 2; gbc.gridy = row; controlPanel.add(new JLabel("Центр Y:"), gbc);
        cyEntry = new JTextField("25", 5); gbc.gridx = 3; controlPanel.add(cyEntry, gbc);
        row++;

        // Радиус
        gbc.gridx = 0; gbc.gridy = row; controlPanel.add(new JLabel("Радиус:"), gbc);
        radiusEntry = new JTextField("20", 5); gbc.gridx = 1; controlPanel.add(radiusEntry, gbc);
        row++;
        
        // Ширина/Высота поля и кнопка изменения размера
        gbc.gridx = 0; gbc.gridy = row; controlPanel.add(new JLabel("Ширина поля:"), gbc);
        widthEntry = new JTextField(String.valueOf(CANVAS_WIDTH), 5); gbc.gridx = 1; controlPanel.add(widthEntry, gbc);
        gbc.gridx = 2; gbc.gridy = row; controlPanel.add(new JLabel("Высота поля:"), gbc);
        heightEntry = new JTextField(String.valueOf(CANVAS_HEIGHT), 5); gbc.gridx = 3; controlPanel.add(heightEntry, gbc);
        
        JButton buttonResize = new JButton("Изменить размер поля");
        buttonResize.addActionListener(e -> onResizeClicked());
        gbc.gridx = 4; gbc.gridy = row; gbc.gridwidth = 2; controlPanel.add(buttonResize, gbc);
        gbc.gridwidth = 1;
        row++;
        
        // Масштаб
        gbc.gridx = 4; gbc.gridy = 0; controlPanel.add(new JLabel("Масштаб:"), gbc);
        SpinnerNumberModel scaleModel = new SpinnerNumberModel(pixelScale, 2, 100, 1);
        scaleSpin = new JSpinner(scaleModel);
        scaleSpin.addChangeListener(e -> onScaleChanged());
        gbc.gridx = 5; controlPanel.add(scaleSpin, gbc);

        // Задержка
        gbc.gridx = 4; gbc.gridy = 1; controlPanel.add(new JLabel("Задержка (с):"), gbc);
        SpinnerNumberModel delayModel = new SpinnerNumberModel(stepDelay, 0.001, 0.5, 0.001);
        delaySpin = new JSpinner(delayModel);
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(delaySpin, "0.000");
        delaySpin.setEditor(editor);
        gbc.gridx = 5; controlPanel.add(delaySpin, gbc);
        
        // Чекбоксы алгоритмов
        int rowAlgo = 0;
        checkSequential = new JCheckBox("Пошаговый (Красный)"); gbc.gridx = 6; gbc.gridy = rowAlgo++; controlPanel.add(checkSequential, gbc);
        checkDDA = new JCheckBox("ЦДА (Зеленый)"); gbc.gridx = 6; gbc.gridy = rowAlgo++; controlPanel.add(checkDDA, gbc);
        checkBresenham = new JCheckBox("Брезенхем (Синий)"); gbc.gridx = 6; gbc.gridy = rowAlgo++; controlPanel.add(checkBresenham, gbc);
        checkCircle = new JCheckBox("Окр. Брезенхема (Фиол.)"); gbc.gridx = 6; gbc.gridy = rowAlgo++; controlPanel.add(checkCircle, gbc);
        checkAntialiased = new JCheckBox("Сглаженный (Черный)"); gbc.gridx = 6; gbc.gridy = rowAlgo++; controlPanel.add(checkAntialiased, gbc);

        // Кнопки действия
        int rowButtons = Math.max(row, rowAlgo);
        
        JButton buttonDraw = new JButton("Нарисовать (Пошагово)");
        buttonDraw.addActionListener(e -> onDrawClicked());
        gbc.gridx = 0; gbc.gridy = rowButtons; gbc.gridwidth = 3; controlPanel.add(buttonDraw, gbc);
        
        JButton buttonClear = new JButton("Очистить");
        buttonClear.addActionListener(e -> onClearClicked());
        gbc.gridx = 3; gbc.gridy = rowButtons; gbc.gridwidth = 3; controlPanel.add(buttonClear, gbc);

        buttonDrawReal = new JButton("Наложить 'реальную' линию");
        buttonDrawReal.addActionListener(e -> onDrawRealClicked());
        gbc.gridx = 6; gbc.gridy = rowButtons; gbc.gridwidth = 1; controlPanel.add(buttonDrawReal, gbc);
        
        contentPane.add(controlPanel);
    }
    
    // --- Canvas Panel ---
    private class CanvasPanel extends JPanel {
        private BufferedImage image;
        private int width;
        private int height;
        private int scale;

        public CanvasPanel(int width, int height, int scale) {
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        }
        
        public void setDimensions(int newWidth, int newHeight, int newScale) {
            this.width = newWidth;
            this.height = newHeight;
            this.scale = newScale;
            this.image = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_ARGB);
            // Устанавливаем предпочтительный размер для правильного центрирования
            int prefSize = Math.max(newWidth, newHeight) * newScale;
            setPreferredSize(new Dimension(prefSize + 100, prefSize + 100));
            revalidate();
        }

        public BufferedImage getImage() {
            return image;
        }
        
        public int getPixelScale() { return scale; }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g;
            
            int allocatedWidth = getWidth();
            int allocatedHeight = getHeight();

            int centeredWidth = width * scale;
            int centeredHeight = height * scale;
            
            int offsetX = (allocatedWidth - centeredWidth) / 2;
            int offsetY = (allocatedHeight - centeredHeight) / 2;

            g2d.translate(offsetX, offsetY);
            
            // 1. Отрисовка пиксельных данных
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2d.drawImage(image, 0, 0, centeredWidth, centeredHeight, null);

            // 2. Отрисовка сетки
            g2d.setColor(new Color(204, 204, 204)); // 0.8, 0.8, 0.8
            for (int i = 0; i <= width; i++) {
                g2d.drawLine(i * scale, 0, i * scale, centeredHeight);
            }
            for (int j = 0; j <= height; j++) {
                g2d.drawLine(0, j * scale, centeredWidth, j * scale);
            }
            
            // 3. Отрисовка 'реальной' линии
            if (isRealLineActive) {
                try {
                    double x1 = Double.parseDouble(x1Entry.getText());
                    double y1 = Double.parseDouble(y1Entry.getText());
                    double x2 = Double.parseDouble(x2Entry.getText());
                    double y2 = Double.parseDouble(y2Entry.getText());
                    
                    g2d.setColor(Color.BLUE);
                    g2d.setStroke(new BasicStroke(0.5f)); // Тонкая линия
                    
                    // Переводим из пиксельных координат в координаты канваса
                    int drawX1 = (int) Math.round((x1 + 0.5) * scale);
                    int drawY1 = (int) Math.round((y1 + 0.5) * scale);
                    int drawX2 = (int) Math.round((x2 + 0.5) * scale);
                    int drawY2 = (int) Math.round((y2 + 0.5) * scale);
                    
                    g2d.drawLine(drawX1, drawY1, drawX2, drawY2);
                    
                } catch (NumberFormatException e) {
                    // Игнорируем ошибки ввода
                }
            }

            // 4. Отрисовка координат (координатная сетка)
            g2d.translate(-offsetX, -offsetY); // Возвращаемся в начало для рисования меток
            g2d.setColor(Color.WHITE); 
            int fontSize = Math.max(10, (int)(scale * 0.7)); 
            g2d.setFont(new Font("Arial", Font.PLAIN, fontSize));
            
            int labelStep = 5; 
            
            // Метки X
            for (int i = 0; i <= width; i += labelStep) {
                String text = String.valueOf(i);
                FontMetrics fm = g2d.getFontMetrics();
                int textWidth = fm.stringWidth(text);
                g2d.drawString(text, offsetX + i * scale - textWidth / 2, offsetY - 10);
            }

            // Метки Y
            for (int j = 0; j <= height; j += labelStep) {
                String text = String.valueOf(j);
                FontMetrics fm = g2d.getFontMetrics();
                int textWidth = fm.stringWidth(text);
                int ascent = fm.getAscent();
                g2d.drawString(text, offsetX - textWidth - 10, offsetY + j * scale + ascent / 3);
            }
        }
    }
    
    // --- Алгоритмы отрисовки (Итераторы заменяют Python-генераторы) ---

    // Вспомогательная функция (эквивалент Python's round() для флоат)
    private static int round(double value) {
        return (int) Math.round(value);
    }

    /**
     * Пошаговый алгоритм (примитивный).
     * Эквивалент draw_gappy_line_generator.
     */
    private Iterator<Point> drawGappyLineGenerator(int x1, int y1, int x2, int y2) {
        return new Iterator<Point>() {
            private int dx = x2 - x1;
            private int dy = y2 - y1;
            private int sx = (dx > 0) ? 1 : (dx < 0) ? -1 : 0;
            private double k = (dx != 0) ? (double) dy / dx : 0;
            private int currentX = x1;
            private double currentY = y1;
            
            // Для вертикальной линии
            private int verticalY = Math.min(y1, y2);
            private int verticalMaxY = Math.max(y1, y2);
            private boolean isVertical = dx == 0;
            
            @Override
            public boolean hasNext() {
                if (isVertical) {
                    return verticalY <= verticalMaxY;
                }
                return (sx > 0) ? currentX <= x2 : currentX >= x2;
            }

            @Override
            public Point next() {
                if (isVertical) {
                    if (verticalY <= verticalMaxY) {
                        return new Point(x1, verticalY++);
                    }
                    throw new java.util.NoSuchElementException();
                }
                
                if (hasNext()) {
                    Point p = new Point(currentX, round(currentY));
                    currentX += sx;
                    currentY += k * sx;
                    return p;
                }
                throw new java.util.NoSuchElementException();
            }
        };
    }
    
    /**
     * Алгоритм ЦДА (DDA).
     * Эквивалент draw_dda_generator.
     */
    private Iterator<Point> drawDDAGenerator(int x1, int y1, int x2, int y2) {
        return new Iterator<Point>() {
            private int dx = x2 - x1;
            private int dy = y2 - y1;
            private int steps = Math.max(Math.abs(dx), Math.abs(dy));
            private double xInc = (steps == 0) ? 0 : (double) dx / steps;
            private double yInc = (steps == 0) ? 0 : (double) dy / steps;
            private double x = x1;
            private double y = y1;
            private int currentStep = 0;
            
            @Override
            public boolean hasNext() {
                return currentStep <= steps;
            }

            @Override
            public Point next() {
                if (hasNext()) {
                    Point p = new Point(round(x), round(y));
                    x += xInc;
                    y += yInc;
                    currentStep++;
                    return p;
                }
                throw new java.util.NoSuchElementException();
            }
        };
    }

    /**
     * Алгоритм Брезенхема (линия).
     * Эквивалент draw_bresenham_line_generator.
     */
    private Iterator<Point> drawBresenhamLineGenerator(int x1, int y1, int x2, int y2) {
        return new Iterator<Point>() {
            private int dx = Math.abs(x2 - x1);
            private int dy = Math.abs(y2 - y1);
            private int sx = x1 < x2 ? 1 : -1;
            private int sy = y1 < y2 ? 1 : -1;
            private int err = dx - dy;
            private int currentX = x1;
            private int currentY = y1;
            private boolean finished = false;

            @Override
            public boolean hasNext() {
                return !finished;
            }

            @Override
            public Point next() {
                if (!hasNext()) {
                    throw new java.util.NoSuchElementException();
                }
                
                Point p = new Point(currentX, currentY);

                if (currentX == x2 && currentY == y2) {
                    finished = true;
                } else {
                    int e2 = 2 * err;
                    
                    if (e2 > -dy) {
                        err -= dy;
                        currentX += sx;
                    }
                    if (e2 < dx) {
                        err += dx;
                        currentY += sy;
                    }
                }
                return p;
            }
        };
    }
    
    /**
     * Алгоритм Брезенхема (окружность).
     * Эквивалент draw_bresenham_circle_generator (использует итератор DrawCirclePointsIterator).
     */
    private Iterator<Point> drawBresenhamCircleGenerator(int cx, int cy, int r) {
        return new Iterator<Point>() {
            private int x = 0;
            private int y = r;
            private int d = 3 - 2 * r; // Начальный параметр решения
            private boolean first = true;
            private boolean finished = false;
            private DrawCirclePointsIterator octantIterator = new DrawCirclePointsIterator(cx, cy, x, y);

            @Override
            public boolean hasNext() {
                return !finished;
            }

            @Override
            public Point next() {
                if (!hasNext()) {
                    throw new java.util.NoSuchElementException();
                }

                if (octantIterator.hasNext()) {
                    return octantIterator.next();
                }
                
                if (x >= y) {
                    finished = true;
                    throw new java.util.NoSuchElementException();
                }

                // Переход к следующему пикселю
                if (d < 0) {
                    d = d + 4 * x + 6;
                } else {
                    d = d + 4 * (x - y) + 10;
                    y--;
                }
                x++;
                
                octantIterator = new DrawCirclePointsIterator(cx, cy, x, y);
                
                // Рекурсивный вызов, чтобы получить точку сразу
                return octantIterator.next(); 
            }
            
            // Итератор для 8 точек симметрии
            private class DrawCirclePointsIterator implements Iterator<Point> {
                private final int cx, cy, pX, pY;
                private int index = 0;
                private final Point[] points = new Point[8];

                public DrawCirclePointsIterator(int cx, int cy, int x, int y) {
                    this.cx = cx;
                    this.cy = cy;
                    this.pX = x;
                    this.pY = y;
                    points[0] = new Point(cx + x, cy + y);
                    points[1] = new Point(cx - x, cy + y);
                    points[2] = new Point(cx + x, cy - y);
                    points[3] = new Point(cx - x, cy - y);
                    
                    if (x != y) {
                        points[4] = new Point(cx + y, cy + x);
                        points[5] = new Point(cx - y, cy + x);
                        points[6] = new Point(cx + y, cy - x);
                        points[7] = new Point(cx - y, cy - x);
                    } else {
                        // Если x=y, то 4 точки уже нарисованы, остальные null
                        for (int i = 4; i < 8; i++) points[i] = null;
                    }
                }

                @Override
                public boolean hasNext() {
                    while (index < 8 && points[index] == null) {
                        index++;
                    }
                    return index < 8;
                }

                @Override
                public Point next() {
                    if (!hasNext()) {
                        throw new java.util.NoSuchElementException();
                    }
                    return points[index++];
                }
            }
        };
    }

    /**
     * Алгоритм сглаживания Ву.
     * Эквивалент draw_antialiased_line_generator.
     * ИСПРАВЛЕНА ОШИБКА "local variables referenced from an inner class must be final"
     */
    private Iterator<Point> drawAntialiasedLineGenerator(int x1, int y1, int x2, int y2) {
        
        // --- 1. Вся изменяющая логика (своппинг) вынесена сюда (вне итератора) ---
        int temp;
        
        // Обмен осей, если линия крутая
        boolean steep = Math.abs(y2 - y1) > Math.abs(x2 - x1);
        
        if (steep) {
            temp = x1; x1 = y1; y1 = temp;
            temp = x2; x2 = y2; y2 = temp;
        }
        
        // Сортировка по X
        if (x1 > x2) {
            temp = x1; x1 = x2; x2 = temp;
            temp = y1; y1 = y2; y2 = temp;
        }

        // --- 2. Создание final (effectively final) переменных для итератора ---
        // Эти переменные содержат окончательные, обработанные координаты.
        final int x1_final = x1;
        final int y1_final = y1;
        final int x2_final = x2;
        final int y2_final = y2;
        final boolean steep_final = steep;

        final int dx = x2_final - x1_final;
        final int dy = y2_final - y1_final;
        final double gradient = (dx != 0) ? (double) dy / dx : 0.0;
        
        // y-пересечение в x1. CurrentY в итераторе будет стартовать с этого значения.
        final double initialCurrentY = y1_final + gradient * (x1_final - x1_final);
        
        // --- 3. Итератор теперь использует только final-переменные ---
        return new Iterator<Point>() {
            // Вспомогательные функции
            private double fpart(double x) { return x - Math.floor(x); }
            private double rfpart(double x) { return 1.0 - fpart(x); }

            // Переменные состояния итератора
            private int currentX = x1_final;
            private double currentY = initialCurrentY;
            
            // Итератор должен выдавать две точки на каждом шаге
            private int stepIndex = 0; // 0 - первая точка, 1 - вторая точка
            

            @Override
            public boolean hasNext() {
                // Если мы выдаем вторую точку, то currentX еще не инкрементирован
                return currentX <= x2_final;
            }

            @Override
            public Point next() {
                if (!hasNext()) {
                    throw new java.util.NoSuchElementException();
                }
                
                int x = currentX;
                int yInt = (int) Math.floor(currentY);
                int alpha;
                Point p;

                if (stepIndex == 0) {
                    // Первая точка (ближе к линии)
                    alpha = (int) (rfpart(currentY) * 255);
                    p = steep_final ? new Point(yInt, x, alpha) : new Point(x, yInt, alpha);
                    stepIndex = 1;
                    return p;
                } else {
                    // Вторая точка (дальше от линии)
                    alpha = (int) (fpart(currentY) * 255);
                    p = steep_final ? new Point(yInt + 1, x, alpha) : new Point(x, yInt + 1, alpha);
                    
                    // Переход к следующему шагу в цикле
                    currentY += gradient;
                    currentX++;
                    stepIndex = 0;
                    return p;
                }
            }
        };
    }
    
    // --- Управление канвасом и пикселями ---

    private void clearCanvas() {
        BufferedImage image = drawingArea.getImage();
        // Заполнение белым цветом (ARGB = 255, 255, 255, 255)
        int white = (255 << 24) | (255 << 16) | (255 << 8) | 255;
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, white);
            }
        }
    }
    
    /**
     * Установка пикселя с наложением.
     * Эквивалент _set_pixel_instant.
     * Примечание: Java RGB: 0xFFRRGGBB. Python BGR. 
     */
    private void setPixelInstant(int x, int y, Color color, int alpha) {
        if (x < 0 || x >= CANVAS_WIDTH || y < 0 || y >= CANVAS_HEIGHT) {
            return;
        }

        BufferedImage image = drawingArea.getImage();
        int currentARGB = image.getRGB(x, y);
        
        // Извлекаем текущие компоненты (0-255)
        int aCurrent = (currentARGB >> 24) & 0xFF;
        int rCurrent = (currentARGB >> 16) & 0xFF;
        int gCurrent = (currentARGB >> 8) & 0xFF;
        int bCurrent = (currentARGB >> 0) & 0xFF;

        int rNew = color.getRed();
        int gNew = color.getGreen();
        int bNew = color.getBlue();
        int aNew = Math.min(255, Math.max(0, alpha));
        
        // Проверка на белый фон (эквивалент (a_current == 255 and BGR == 255) в Python)
        boolean isWhiteBackground = (aCurrent == 255 && rCurrent == 255 && gCurrent == 255 && bCurrent == 255);
        
        int rOut, gOut, bOut, aOut;

        if (isWhiteBackground) {
            // Смешивание с белым фоном (обычное альфа-смешивание)
            double alphaNewNorm = aNew / 255.0;
            
            rOut = (int) (rNew * alphaNewNorm + rCurrent * (1 - alphaNewNorm));
            gOut = (int) (gNew * alphaNewNorm + gCurrent * (1 - alphaNewNorm));
            bOut = (int) (bNew * alphaNewNorm + bCurrent * (1 - alphaNewNorm));
            aOut = 255; // Фон остается непрозрачным
        } else {
            // Наложение (простое сложение, как в Python-коде, если фон не белый)
            // Это не стандартный альфа-блендинг, а простое суммирование яркости/альфы
            rOut = Math.min(255, rCurrent + rNew);
            gOut = Math.min(255, gCurrent + gNew);
            bOut = Math.min(255, bCurrent + bNew);
            aOut = Math.min(255, aCurrent + aNew);
        }
        
        // Собираем новый ARGB цвет
        int newARGB = (aOut << 24) | (rOut << 16) | (gOut << 8) | bOut;
        image.setRGB(x, y, newARGB);
    }

    // --- Обработчики событий ---

    private void processNextTask() {
        if (!drawingTasks.isEmpty()) {
            DrawingTask task = drawingTasks.peek();
            
            if (task.generator.hasNext()) {
                Point result = task.generator.next();
                
                int x = result.x;
                int y = result.y;
                int alpha = (result.alphaCustom != -1) ? result.alphaCustom : task.alpha;
                
                setPixelInstant(x, y, task.color, alpha);
                drawingArea.repaint();
            } else {
                drawingTasks.poll(); // Задача завершена, удаляем
                
                // Если есть следующая задача, запускаем ее немедленно
                if (!drawingTasks.isEmpty()) {
                    drawTimer.setDelay((int) (stepDelay * 1000));
                    drawTimer.restart();
                } else {
                    drawTimer.stop();
                    drawingArea.repaint();
                }
            }
        }
    }

    private void onDrawClicked() {
        onClearClicked();
        
        try {
            int x1 = Integer.parseInt(x1Entry.getText());
            int y1 = Integer.parseInt(y1Entry.getText());
            int x2 = Integer.parseInt(x2Entry.getText());
            int y2 = Integer.parseInt(y2Entry.getText());
            int r = Integer.parseInt(radiusEntry.getText());
            int cx = Integer.parseInt(cxEntry.getText());
            int cy = Integer.parseInt(cyEntry.getText());

            final int LINE_ALPHA = 180;

            if (checkSequential.isSelected()) {
                drawingTasks.add(new DrawingTask(drawGappyLineGenerator(x1, y1, x2, y2), RED_COLOR, LINE_ALPHA));
            }
            if (checkDDA.isSelected()) {
                drawingTasks.add(new DrawingTask(drawDDAGenerator(x1, y1, x2, y2), GREEN_COLOR, LINE_ALPHA));
            }
            if (checkBresenham.isSelected()) {
                drawingTasks.add(new DrawingTask(drawBresenhamLineGenerator(x1, y1, x2, y2), BLUE_COLOR, LINE_ALPHA));
            }
            if (checkCircle.isSelected()) {
                drawingTasks.add(new DrawingTask(drawBresenhamCircleGenerator(cx, cy, r), PURPLE_COLOR, LINE_ALPHA));
            }
            if (checkAntialiased.isSelected()) {
                // Для сглаживания альфа-канал уже встроен в Point
                drawingTasks.add(new DrawingTask(drawAntialiasedLineGenerator(x1, y1, x2, y2), BLACK_COLOR, 255));
            }
            
            if (!drawingTasks.isEmpty()) {
                stepDelay = (double) delaySpin.getValue();
                int delayMs = (int) (stepDelay * 1000);
                
                // Инициализация или перезапуск таймера
                if (drawTimer != null) {
                    drawTimer.stop();
                }
                drawTimer = new Timer(delayMs, e -> processNextTask());
                drawTimer.setInitialDelay(0);
                drawTimer.start();
            } else {
                drawingArea.repaint();
            }

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Ошибка: Введите корректные числа для координат и радиуса.", "Ошибка ввода", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void onClearClicked() {
        if (drawTimer != null) {
            drawTimer.stop();
        }
        drawingTasks.clear();
        clearCanvas();
        drawingArea.repaint();
    }
    
    private void onScaleChanged() {
        try {
            pixelScale = (int) scaleSpin.getValue();
            drawingArea.setDimensions(CANVAS_WIDTH, CANVAS_HEIGHT, pixelScale);
            drawingArea.repaint();
        } catch (Exception e) {
            // Игнорируем ошибки спиннера
        }
    }
    
    private void onDrawRealClicked() {
        isRealLineActive = !isRealLineActive;
        if (isRealLineActive) {
            buttonDrawReal.setText("Скрыть 'реальную' линию");
        } else {
            buttonDrawReal.setText("Наложить 'реальную' линию");
        }
        drawingArea.repaint();
    }

    private void onResizeClicked() {
        try {
            int newWidth = Integer.parseInt(widthEntry.getText());
            int newHeight = Integer.parseInt(heightEntry.getText());
            
            if (newWidth < 10 || newHeight < 10 || newWidth > 200 || newHeight > 200) {
                JOptionPane.showMessageDialog(this, "Ошибка: Размеры поля должны быть от 10 до 200.", "Ошибка размера", JOptionPane.ERROR_MESSAGE);
                return;
            }

            onClearClicked();
            
            CANVAS_WIDTH = newWidth;
            CANVAS_HEIGHT = newHeight;
            
            // Обновляем размеры канваса
            drawingArea.setDimensions(CANVAS_WIDTH, CANVAS_HEIGHT, pixelScale);
            clearCanvas();
            drawingArea.repaint();

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Ошибка: Введите корректные целые числа для размеров поля.", "Ошибка ввода", JOptionPane.ERROR_MESSAGE);
        }
    }


    // --- Точка входа ---
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new RasterApp());
    }
}