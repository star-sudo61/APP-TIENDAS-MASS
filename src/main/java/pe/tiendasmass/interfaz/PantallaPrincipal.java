package pe.tiendasmass.interfaz;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import pe.tiendasmass.datos.ConsultasInventario;
import pe.tiendasmass.datos.LoteConProducto;

/**
 * Pantalla principal del inventario. Lee y registra lotes solo a través de
 * {@link ConsultasInventario#listarLotes()}, {@link ConsultasInventario#filtrarPorCategoria(String)}
 * y {@link ConsultasInventario#registrarLote(String, String, int, LocalDate, LocalDate)}.
 */
public final class PantallaPrincipal extends JFrame {
    private static final String TODAS = "Todas";
    private static final DateTimeFormatter FECHA_VISIBLE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color ROJO = new Color(183, 28, 36);
    private static final Color ROJO_OSCURO = new Color(122, 16, 22);
    private static final Color AMARILLO = new Color(255, 196, 0);
    private static final Color FONDO = new Color(244, 245, 247);
    private static final Color TEXTO = new Color(33, 37, 41);
    private static final Color VENCIDO = new Color(255, 214, 218);
    private static final Color BLOQUEADO_PREV = new Color(242, 215, 238);
    private static final Color SIN_STOCK = new Color(233, 236, 239);
    private static final Color ALERTA_ROJA = new Color(255, 228, 225);
    private static final Color ALERTA_AMARILLA = new Color(255, 248, 214);
    private static final Color ALERTA_VERDE = new Color(232, 248, 236);

    private static final int COL_LOTE = 0;
    private static final int COL_SKU = 1;
    private static final int COL_PRODUCTO = 2;
    private static final int COL_CATEGORIA = 3;
    private static final int COL_PRECIO = 4;
    private static final int COL_UNIDADES = 5;
    private static final int COL_INGRESO = 6;
    private static final int COL_CADUCIDAD = 7;
    private static final int COL_DIAS = 8;
    private static final int COL_DESCUENTO = 9;
    private static final int COL_OFERTA = 10;
    private static final int COL_ESTADO = 11;

    private final ConsultasInventario consultas;
    private final LocalDate hoy = LocalDate.now();
    private final ModeloInventario modelo = new ModeloInventario();
    private final JTable tabla = new JTable(modelo);
    private final TableRowSorter<ModeloInventario> orden = new TableRowSorter<>(modelo);
    private final JComboBox<String> categoria = new JComboBox<>(new String[] {TODAS, "Perecible", "No Perecible"});
    private final JTextField busqueda = new JTextField(24);
    private final JLabel resumen = new JLabel(" ");
    private final JLabel mensaje = new JLabel(" ");
    private final JTextField loteId = new JTextField(12);
    private final JComboBox<String> productos = new JComboBox<>();
    private final JSpinner cantidad = new JSpinner(new SpinnerNumberModel(1, 0, 1_000_000, 1));
    private final JTextField fechaIngreso = new JTextField(hoy.toString(), 12);
    private final JTextField fechaCaducidad = new JTextField(12);
    private String ultimaSugerencia = "";

    public PantallaPrincipal(ConsultasInventario consultas) {
        super("Tiendas Mass — Inventario");
        this.consultas = consultas;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setContentPane(construir());
        configurarTabla();
        busqueda.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                aplicarBusqueda();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                aplicarBusqueda();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                aplicarBusqueda();
            }
        });
        categoria.addActionListener(e -> recargar());
        setMinimumSize(new Dimension(1100, 680));
        setSize(1280, 780);
        setLocationRelativeTo(null);
        recargar();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Si el look del sistema no está disponible, Swing usa el suyo.
            }
            try {
                ConsultasInventario consultas = new ConsultasInventario();
                PantallaPrincipal pantalla = new PantallaPrincipal(consultas);
                pantalla.addWindowListener(new java.awt.event.WindowAdapter() {
                    @Override
                    public void windowClosing(java.awt.event.WindowEvent e) {
                        cerrar(consultas);
                    }
                });
                pantalla.setVisible(true);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(
                        null,
                        "No se pudo abrir la base de datos: " + e.getMessage(),
                        "Tiendas Mass",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private JComponent construir() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(FONDO);
        raiz.add(encabezado(), BorderLayout.NORTH);
        raiz.add(new JScrollPane(tabla), BorderLayout.CENTER);
        raiz.add(pie(), BorderLayout.SOUTH);
        return raiz;
    }

    private JComponent encabezado() {
        JPanel marca = new JPanel(new BorderLayout(16, 0));
        marca.setBackground(ROJO);
        marca.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel titulo = new JLabel("Tiendas Mass");
        titulo.setForeground(Color.WHITE);
        titulo.setFont(fuente(Font.BOLD, 26f));
        JLabel subtitulo = new JLabel("Inventario de lotes, vencimientos y descuentos progresivos");
        subtitulo.setForeground(new Color(255, 214, 214));
        subtitulo.setFont(fuente(Font.PLAIN, 14f));
        JPanel titulos = new JPanel(new BorderLayout());
        titulos.setOpaque(false);
        titulos.add(titulo, BorderLayout.NORTH);
        titulos.add(subtitulo, BorderLayout.SOUTH);

        JLabel fecha = new JLabel("Hoy " + FECHA_VISIBLE.format(hoy));
        fecha.setForeground(AMARILLO);
        fecha.setFont(fuente(Font.BOLD, 16f));
        marca.add(titulos, BorderLayout.WEST);
        marca.add(fecha, BorderLayout.EAST);

        JPanel herramientas = new JPanel(new BorderLayout(12, 8));
        herramientas.setBackground(Color.WHITE);
        herramientas.setBorder(new EmptyBorder(10, 16, 10, 16));

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filtros.setOpaque(false);
        filtros.add(etiqueta("Categoría"));
        categoria.setFont(fuente(Font.PLAIN, 13f));
        filtros.add(categoria);
        filtros.add(etiqueta("Buscar"));
        busqueda.setFont(fuente(Font.PLAIN, 13f));
        busqueda.setToolTipText("Filtra por lote, SKU o nombre dentro de la categoría elegida");
        filtros.add(busqueda);
        JButton actualizar = boton("Actualizar");
        actualizar.addActionListener(e -> recargar());
        filtros.add(actualizar);

        JLabel leyenda = new JLabel("<html>" + DescuentoProgresivo.LEYENDA + "</html>");
        leyenda.setFont(fuente(Font.PLAIN, 12f));
        leyenda.setForeground(new Color(80, 84, 90));
        herramientas.add(filtros, BorderLayout.NORTH);
        herramientas.add(leyenda, BorderLayout.SOUTH);

        JPanel norte = new JPanel(new BorderLayout());
        norte.add(marca, BorderLayout.NORTH);
        norte.add(herramientas, BorderLayout.SOUTH);
        return norte;
    }

    private JComponent pie() {
        JPanel sur = new JPanel(new BorderLayout());
        sur.setBackground(FONDO);

        resumen.setBorder(new EmptyBorder(8, 16, 4, 16));
        resumen.setFont(fuente(Font.PLAIN, 13f));
        resumen.setForeground(TEXTO);
        sur.add(resumen, BorderLayout.NORTH);

        JPanel formulario = new JPanel(new GridBagLayout());
        formulario.setBackground(Color.WHITE);
        formulario.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(220, 222, 226)),
                        "Registrar lote"),
                new EmptyBorder(4, 16, 14, 16)));

        productos.setEditable(true);
        productos.setPreferredSize(new Dimension(280, 28));
        cantidad.setPreferredSize(new Dimension(90, 28));
        loteId.setFont(fuente(Font.PLAIN, 13f));
        fechaIngreso.setFont(fuente(Font.PLAIN, 13f));
        fechaCaducidad.setFont(fuente(Font.PLAIN, 13f));
        fechaCaducidad.setToolTipText("Formato AAAA-MM-DD");
        fechaIngreso.setToolTipText("Formato AAAA-MM-DD");

        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 6, 4, 6);
        gc.anchor = GridBagConstraints.WEST;
        agregarCampo(formulario, gc, 0, "Lote", loteId);
        agregarCampo(formulario, gc, 1, "Producto", productos);
        agregarCampo(formulario, gc, 2, "Unidades", cantidad);
        agregarCampo(formulario, gc, 3, "Ingreso", fechaIngreso);
        agregarCampo(formulario, gc, 4, "Vencimiento", fechaCaducidad);

        JButton registrar = boton("Registrar lote");
        registrar.addActionListener(e -> registrarLote());
        java.awt.event.ActionListener registrarConEnter = e -> registrarLote();
        loteId.addActionListener(registrarConEnter);
        fechaIngreso.addActionListener(registrarConEnter);
        fechaCaducidad.addActionListener(registrarConEnter);
        gc.gridx = 5;
        gc.gridy = 1;
        gc.anchor = GridBagConstraints.SOUTHWEST;
        formulario.add(registrar, gc);

        mensaje.setFont(fuente(Font.PLAIN, 13f));
        gc.gridx = 0;
        gc.gridy = 2;
        gc.gridwidth = 6;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        formulario.add(mensaje, gc);

        sur.add(formulario, BorderLayout.SOUTH);
        return sur;
    }

    private void configurarTabla() {
        tabla.setRowSorter(orden);
        tabla.setFillsViewportHeight(true);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tabla.setRowHeight(28);
        tabla.setFont(fuente(Font.PLAIN, 13f));
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setAutoCreateRowSorter(false);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getTableHeader().setFont(fuente(Font.BOLD, 13f));
        tabla.getTableHeader().setBackground(ROJO_OSCURO);
        tabla.getTableHeader().setForeground(Color.WHITE);
        tabla.setShowVerticalLines(false);
        tabla.setGridColor(new Color(230, 232, 236));
        tabla.setSelectionBackground(new Color(255, 236, 214));
        tabla.setSelectionForeground(TEXTO);

        RenderFila render = new RenderFila();
        for (int columna = 0; columna < modelo.getColumnCount(); columna++) {
            tabla.getColumnModel().getColumn(columna).setCellRenderer(render);
            tabla.getColumnModel().getColumn(columna).setHeaderRenderer(new RenderEncabezado());
        }
        int[] anchos = {90, 90, 280, 110, 120, 90, 100, 110, 70, 100, 120, 120};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        orden.setSortKeys(List.of(new javax.swing.RowSorter.SortKey(COL_DIAS, javax.swing.SortOrder.ASCENDING)));
        tabla.setToolTipText("");
        tabla.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent e) {
                int filaVista = tabla.rowAtPoint(e.getPoint());
                if (filaVista < 0) {
                    tabla.setToolTipText(null);
                    return;
                }
                Fila fila = modelo.fila(tabla.convertRowIndexToModel(filaVista));
                String oferta = fila.descuento().precioOferta() == null
                        ? "venta bloqueada / no disponible"
                        : soles(fila.descuento().precioOferta());
                tabla.setToolTipText(fila.lote().nombre()
                        + " · " + fila.lote().loteId()
                        + " · vence " + FECHA_VISIBLE.format(fila.lote().fechaCaducidad())
                        + " · " + fila.descuento().estado()
                        + " · oferta " + oferta);
            }
        });
    }

    private void recargar() {
        try {
            List<LoteConProducto> todos = consultas.listarLotes();
            fusionarProductos(todos);
            sugerirLote(todos);
            String cat = (String) categoria.getSelectedItem();
            List<LoteConProducto> visibles = cat == null || TODAS.equals(cat)
                    ? todos
                    : consultas.filtrarPorCategoria(cat);
            modelo.mostrar(visibles, hoy);
            aplicarBusqueda();
        } catch (RuntimeException | SQLException e) {
            mostrarError(e);
        }
    }

    private void registrarLote() {
        try {
            cantidad.commitEdit();
        } catch (ParseException e) {
            mostrarError(new IllegalArgumentException("La cantidad debe ser un número entero."));
            return;
        }
        String id = loteId.getText();
        String sku = skuDe(valorCombo(productos));
        int unidades = ((Number) cantidad.getValue()).intValue();
        try {
            LocalDate ingreso = leerFecha(fechaIngreso.getText(), "La fecha de ingreso");
            LocalDate caducidad = leerFecha(fechaCaducidad.getText(), "La fecha de vencimiento");
            consultas.registrarLote(id, sku, unidades, ingreso, caducidad);
            if (loteId.getText().trim().equals(id.trim())) {
                loteId.setText("");
                ultimaSugerencia = "";
            }
            fechaCaducidad.setText("");
            mensajeOk("Lote " + id.trim() + " registrado.");
            recargar();
        } catch (RuntimeException | SQLException e) {
            mostrarError(e);
        }
    }

    private void aplicarBusqueda() {
        String texto = busqueda.getText().trim().toLowerCase(Locale.ROOT);
        if (texto.isEmpty()) {
            orden.setRowFilter(null);
        } else {
            orden.setRowFilter(new RowFilter<ModeloInventario, Integer>() {
                @Override
                public boolean include(Entry<? extends ModeloInventario, ? extends Integer> entry) {
                    int fila = entry.getIdentifier();
                    Fila datos = entry.getModel().fila(fila);
                    return datos.lote().loteId().toLowerCase(Locale.ROOT).contains(texto)
                            || datos.lote().sku().toLowerCase(Locale.ROOT).contains(texto)
                            || datos.lote().nombre().toLowerCase(Locale.ROOT).contains(texto);
                }
            });
        }
        actualizarResumen();
    }

    private void actualizarResumen() {
        int lotes = tabla.getRowCount();
        int unidades = 0;
        int conDescuento = 0;
        int vencidos = 0;
        for (int vista = 0; vista < lotes; vista++) {
            Fila fila = modelo.fila(tabla.convertRowIndexToModel(vista));
            unidades += fila.lote().cantidadUnidades();
            if (fila.descuento().vencido()) {
                vencidos++;
            } else if (fila.descuento().porcentaje() > 0) {
                conDescuento++;
            }
        }
        resumen.setText(lotes + " lotes  ·  " + unidades + " unidades  ·  "
                + conDescuento + " con descuento  ·  " + vencidos + " vencidos");
    }

    private void fusionarProductos(List<LoteConProducto> lotes) {
        TreeMap<String, String> mapa = new TreeMap<>();
        for (int i = 0; i < productos.getItemCount(); i++) {
            String item = productos.getItemAt(i);
            mapa.put(skuDe(item), item);
        }
        for (LoteConProducto lote : lotes) {
            mapa.put(lote.sku(), lote.sku() + " — " + lote.nombre());
        }
        Object seleccionado = productos.getSelectedItem();
        productos.removeAllItems();
        for (String item : mapa.values()) {
            productos.addItem(item);
        }
        if (seleccionado != null) {
            productos.setSelectedItem(seleccionado);
        }
    }

    private void sugerirLote(List<LoteConProducto> lotes) {
        String actual = loteId.getText().trim();
        if (!actual.isEmpty() && !actual.equals(ultimaSugerencia)) {
            return;
        }
        int maximo = 0;
        for (LoteConProducto lote : lotes) {
            String id = lote.loteId();
            if (id.regionMatches(true, 0, "LOT-", 0, 4)) {
                try {
                    maximo = Math.max(maximo, Integer.parseInt(id.substring(4)));
                } catch (NumberFormatException ignored) {
                    // Los identificadores que no usan LOT-#### no participan de la sugerencia.
                }
            }
        }
        ultimaSugerencia = String.format("LOT-%04d", maximo + 1);
        loteId.setText(ultimaSugerencia);
    }

    private void mensajeOk(String texto) {
        mensaje.setForeground(new Color(20, 120, 60));
        mensaje.setText(texto);
    }

    private void mostrarError(Exception e) {
        String texto = e.getMessage() == null ? e.toString() : e.getMessage();
        mensaje.setForeground(ROJO);
        mensaje.setText(texto);
        JOptionPane.showMessageDialog(this, texto, "Inventario", JOptionPane.ERROR_MESSAGE);
    }

    private static void cerrar(ConsultasInventario consultas) {
        try {
            consultas.close();
        } catch (SQLException ignored) {
            // La ventana ya se está cerrando.
        }
    }

    private static void agregarCampo(JPanel panel, GridBagConstraints gc, int columna, String titulo, JComponent campo) {
        gc.gridx = columna;
        gc.gridy = 0;
        gc.gridwidth = 1;
        gc.weightx = 0;
        gc.fill = GridBagConstraints.NONE;
        panel.add(etiqueta(titulo), gc);
        gc.gridy = 1;
        panel.add(campo, gc);
    }

    private static JLabel etiqueta(String texto) {
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setFont(fuente(Font.BOLD, 12f));
        etiqueta.setForeground(new Color(70, 74, 80));
        return etiqueta;
    }

    private static JButton boton(String texto) {
        JButton boton = new JButton(texto);
        boton.setFont(fuente(Font.BOLD, 13f));
        boton.setBackground(ROJO);
        boton.setForeground(Color.WHITE);
        boton.setOpaque(true);
        boton.setBorderPainted(false);
        boton.setFocusPainted(false);
        boton.setBorder(new EmptyBorder(8, 14, 8, 14));
        return boton;
    }

    private static Font fuente(int estilo, float tamano) {
        Font base = new Font("Segoe UI", estilo, Math.round(tamano));
        if (!"Segoe UI".equals(base.getFamily())) {
            base = new Font(Font.DIALOG, estilo, Math.round(tamano));
        }
        return base.deriveFont(tamano);
    }

    private static String skuDe(String texto) {
        if (texto == null) {
            return "";
        }
        String limpio = texto.trim();
        int separador = limpio.indexOf(" — ");
        if (separador > 0) {
            return limpio.substring(0, separador).trim();
        }
        return limpio;
    }

    private static String valorCombo(JComboBox<String> combo) {
        Object valor = combo.getEditor().getItem();
        if (valor == null) {
            valor = combo.getSelectedItem();
        }
        return valor == null ? "" : valor.toString();
    }

    private static LocalDate leerFecha(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(campo + " es obligatoria (AAAA-MM-DD).");
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(campo + " debe tener el formato AAAA-MM-DD.");
        }
    }

    private static String soles(double precio) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.US);
        simbolos.setDecimalSeparator('.');
        simbolos.setGroupingSeparator(',');
        return new DecimalFormat("'S/ '#,##0.00", simbolos).format(precio);
    }

    private record Fila(LoteConProducto lote, DescuentoProgresivo.Resultado descuento) {
    }

    private static final class ModeloInventario extends AbstractTableModel {
        private static final String[] COLUMNAS = {
            "Lote", "SKU", "Producto", "Categoría", "Precio regular", "Unidades",
            "Ingreso", "Vencimiento", "Días", "Descuento", "Precio oferta", "Estado"
        };

        private List<Fila> filas = List.of();

        void mostrar(List<LoteConProducto> lotes, LocalDate hoy) {
            filas = lotes.stream()
                    .map(lote -> new Fila(
                            lote,
                            DescuentoProgresivo.aplicar(hoy, lote.fechaCaducidad(), lote.precioRegular(), lote.cantidadUnidades())))
                    .toList();
            fireTableDataChanged();
        }

        Fila fila(int indice) {
            return filas.get(indice);
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNAS[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case COL_PRECIO, COL_OFERTA -> Double.class;
                case COL_UNIDADES, COL_DIAS, COL_DESCUENTO -> Integer.class;
                case COL_INGRESO, COL_CADUCIDAD -> LocalDate.class;
                default -> String.class;
            };
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Fila fila = filas.get(row);
            LoteConProducto lote = fila.lote();
            DescuentoProgresivo.Resultado descuento = fila.descuento();
            return switch (column) {
                case COL_LOTE -> lote.loteId();
                case COL_SKU -> lote.sku();
                case COL_PRODUCTO -> lote.nombre();
                case COL_CATEGORIA -> lote.categoria();
                case COL_PRECIO -> lote.precioRegular();
                case COL_UNIDADES -> lote.cantidadUnidades();
                case COL_INGRESO -> lote.fechaIngreso();
                case COL_CADUCIDAD -> lote.fechaCaducidad();
                case COL_DIAS -> descuento.diasRestantes();
                case COL_DESCUENTO -> descuento.bloqueado() ? null : descuento.porcentaje();
                case COL_OFERTA -> descuento.precioOferta();
                case COL_ESTADO -> descuento.estado();
                default -> "";
            };
        }
    }

    private final class RenderFila extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component componente = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            Fila fila = modelo.fila(table.convertRowIndexToModel(row));
            setFont(fuente(Font.PLAIN, 13f));
            setForeground(TEXTO);
            setHorizontalAlignment(switch (column) {
                case COL_PRECIO, COL_UNIDADES, COL_DIAS, COL_DESCUENTO, COL_OFERTA -> SwingConstants.RIGHT;
                default -> SwingConstants.LEFT;
            });
            if (value instanceof LocalDate fecha) {
                setText(FECHA_VISIBLE.format(fecha));
            } else if ((column == COL_PRECIO || column == COL_OFERTA) && value instanceof Double precio) {
                setText(soles(precio));
            } else if (column == COL_DESCUENTO && value instanceof Integer porcentaje) {
                setText(porcentaje + " %");
            } else if (value == null && (column == COL_DESCUENTO || column == COL_OFERTA)) {
                setText("—");
            }
            if (!isSelected) {
                setBackground(colorFila(fila.descuento()));
                if (fila.descuento().vencido()) {
                    setForeground(ROJO_OSCURO);
                }
            }
            setBorder(new EmptyBorder(0, 8, 0, 8));
            return componente;
        }

        private Color colorFila(DescuentoProgresivo.Resultado descuento) {
            if (descuento.vencido()) {
                return VENCIDO;
            }
            if (descuento.diasRestantes() == 0) {
                return BLOQUEADO_PREV;
            }
            if (descuento.bloqueado()) {
                return SIN_STOCK;
            }
            return switch (descuento.porcentaje()) {
                case 30 -> ALERTA_ROJA;
                case 10 -> ALERTA_AMARILLA;
                default -> ALERTA_VERDE;
            };
        }
    }

    private static final class RenderEncabezado extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setFont(fuente(Font.BOLD, 13f));
            setBackground(ROJO_OSCURO);
            setForeground(Color.WHITE);
            setHorizontalAlignment(SwingConstants.LEFT);
            setBorder(new EmptyBorder(8, 8, 8, 8));
            setOpaque(true);
            return this;
        }
    }
}
