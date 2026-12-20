package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.service.InformeContable.Apunte;
import com.aljawas.backend.payments.service.InformeContable.LineaCategoria;
import com.aljawas.backend.payments.service.InformeContable.LineaCuenta;
import com.aljawas.backend.payments.service.InformeContable.LineaSocio;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Contabilidad en Excel: una hoja de resumen con el balance, el libro diario con filtros, los saldos de socios y los
 * pagos pendientes. Los totales son
 * fórmulas (ya calculadas, para que también se vean en visores que no recalculan).
 */
public final class ExportadorExcel {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String EUROS = "#,##0.00 \"€\";[Red]-#,##0.00 \"€\"";

    private final XSSFWorkbook libro = new XSSFWorkbook();
    private final CellStyle titulo;
    private final CellStyle subtitulo;
    private final CellStyle seccion;
    private final CellStyle cabecera;
    private final CellStyle texto;
    private final CellStyle etiqueta;
    private final CellStyle numero;
    private final CellStyle fecha;
    private final CellStyle euros;
    private final CellStyle eurosTotal;
    private final CellStyle textoTotal;
    private final CellStyle eurosGrande;

    private ExportadorExcel() {
        XSSFColor tinta = color(0x16, 0x14, 0x12);
        XSSFColor papel = color(0xf6, 0xf1, 0xe7);
        XSSFColor azafran = color(0xd7, 0x9a, 0x22);
        XSSFColor gris = color(0x6e, 0x67, 0x5e);

        titulo = estilo(fuente(16, true, tinta));
        subtitulo = estilo(fuente(10, false, gris));
        seccion = estilo(fuente(12, true, tinta));
        seccion.setBorderBottom(BorderStyle.MEDIUM);
        ((XSSFCellStyle) seccion).setBottomBorderColor(azafran);

        cabecera = estilo(fuente(10, true, color(0xff, 0xff, 0xff)));
        ((XSSFCellStyle) cabecera).setFillForegroundColor(tinta);
        cabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        texto = estilo(fuente(10, false, tinta));
        etiqueta = estilo(fuente(10, false, gris));
        numero = estilo(fuente(10, false, gris));
        numero.setAlignment(HorizontalAlignment.LEFT);
        fecha = estilo(fuente(10, false, tinta));
        fecha.setDataFormat(libro.createDataFormat().getFormat("dd/mm/yyyy"));
        fecha.setAlignment(HorizontalAlignment.LEFT);
        euros = estilo(fuente(10, false, tinta));
        euros.setDataFormat(libro.createDataFormat().getFormat(EUROS));

        textoTotal = estilo(fuente(10, true, tinta));
        ((XSSFCellStyle) textoTotal).setFillForegroundColor(papel);
        textoTotal.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        textoTotal.setBorderTop(BorderStyle.THIN);
        eurosTotal = libro.createCellStyle();
        eurosTotal.cloneStyleFrom(textoTotal);
        eurosTotal.setDataFormat(libro.createDataFormat().getFormat(EUROS));

        eurosGrande = estilo(fuente(12, true, tinta));
        eurosGrande.setDataFormat(libro.createDataFormat().getFormat(EUROS));
    }

    public static byte[] generar(InformeContable informe) {
        ExportadorExcel e = new ExportadorExcel();
        e.resumen(informe);
        e.libroDiario(informe);
        e.socios(informe);
        e.acreedores(informe);
        e.libro.getCreationHelper().createFormulaEvaluator().evaluateAll();
        try (XSSFWorkbook libro = e.libro; ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // ========== HOJAS ==========

    private void resumen(InformeContable inf) {
        Sheet h = libro.createSheet("Resumen");
        h.setColumnWidth(0, 34 * 256);
        for (int c = 1; c <= 5; c++) {
            h.setColumnWidth(c, 15 * 256);
        }
        int f = 0;
        celda(h, f++, 0, inf.asociacion().nombre(), titulo);
        String datos = Stream.of(
                inf.asociacion().nif() == null ? null : "NIF " + inf.asociacion().nif(),
                inf.asociacion().numeroRegistro() == null ? null : "Registro " + inf.asociacion().numeroRegistro())
            .filter(Objects::nonNull).collect(Collectors.joining("  ·  "));
        if (!datos.isEmpty()) {
            celda(h, f++, 0, datos, subtitulo);
        }
        if (inf.asociacion().domicilio() != null) {
            celda(h, f++, 0, inf.asociacion().domicilio(), subtitulo);
        }
        f++;
        celda(h, f++, 0, "Contabilidad del " + inf.desde().format(FECHA) + " al " + inf.hasta().format(FECHA), seccion);
        celda(h, f++, 0, "Generado el " + inf.generado().format(FECHA_HORA)
            + (inf.generadoPor() == null ? "" : " por " + inf.generadoPor()), subtitulo);
        f++;

        celda(h, f++, 0, "Resultado del periodo", seccion);
        int filaIngresos = f;
        celda(h, f, 0, "Ingresos", texto);
        importe(h, f++, 1, inf.ingresos(), eurosGrande);
        celda(h, f, 0, "Gastos", texto);
        importe(h, f++, 1, inf.gastos(), eurosGrande);
        celda(h, f, 0, inf.resultado().signum() < 0 ? "Déficit" : "Superávit", textoTotal);
        formula(h, f++, 1, ref(filaIngresos, 1) + "-" + ref(filaIngresos + 1, 1), eurosTotal);
        f++;

        f = categorias(h, f, "Ingresos por categoría", inf.categorias(), "INGRESO");
        f = categorias(h, f, "Gastos por categoría", inf.categorias(), "GASTO");

        celda(h, f++, 0, "Dinero en cuentas", seccion);
        cabeceras(h, f++, "Cuenta", "Tipo", "Al empezar", "Entradas", "Salidas", "Al acabar");
        int primera = f;
        for (LineaCuenta c : inf.cuentas()) {
            celda(h, f, 0, c.nombre(), texto);
            celda(h, f, 1, InformeContable.nombreTipoCuenta(c.tipo()), etiqueta);
            importe(h, f, 2, c.saldoInicial(), euros);
            importe(h, f, 3, c.entradas(), euros);
            importe(h, f, 4, c.salidas(), euros);
            formula(h, f, 5, ref(f, 2) + "+" + ref(f, 3) + "-" + ref(f, 4), euros);
            f++;
        }
        celda(h, f, 0, "Total", textoTotal);
        celda(h, f, 1, "", textoTotal);
        for (int c = 2; c <= 5; c++) {
            sumaColumna(h, f, c, primera, f - 1);
        }
        f += 2;

        celda(h, f++, 0, "Situación al " + inf.hasta().format(FECHA), seccion);
        celda(h, f, 0, "Lo que tiene la asociación", textoTotal);
        celda(h, f++, 1, "", textoTotal);
        int filaActivo = f;
        celda(h, f, 0, "Dinero en cuentas", texto);
        importe(h, f++, 1, inf.dineroFinal(), euros);
        celda(h, f, 0, "Le deben los socios", texto);
        importe(h, f++, 1, inf.debenSocios(), euros);
        celda(h, f, 0, "Total", textoTotal);
        sumaColumna(h, f, 1, filaActivo, f - 1);
        int totalActivo = f++;
        celda(h, f, 0, "Lo que debe", textoTotal);
        celda(h, f++, 1, "", textoTotal);
        int filaPasivo = f;
        celda(h, f, 0, "A socios", texto);
        importe(h, f++, 1, inf.seDebeASocios(), euros);
        celda(h, f, 0, "Pagos pendientes (acreedores)", texto);
        importe(h, f++, 1, inf.pendienteDePago(), euros);
        celda(h, f, 0, "Total", textoTotal);
        sumaColumna(h, f, 1, filaPasivo, f - 1);
        int totalPasivo = f++;
        celda(h, f, 0, "Patrimonio neto", textoTotal);
        formula(h, f++, 1, ref(totalActivo, 1) + "-" + ref(totalPasivo, 1), eurosTotal);
        celda(h, f, 0, "El detalle está en las hojas Socios y Pendientes de pago.", etiqueta);
        f += 2;
        celda(h, f, 0, "Criterio de devengo: los gastos fijos cuentan en el mes que tocaban, aunque se paguen después.", etiqueta);

        h.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
        h.setFitToPage(true);
        h.getPrintSetup().setFitWidth((short) 1);
        h.getPrintSetup().setFitHeight((short) 0);
    }

    private int categorias(Sheet h, int f, String rotulo, List<LineaCategoria> lineas, String tipo) {
        celda(h, f++, 0, rotulo, seccion);
        List<LineaCategoria> deTipo = lineas.stream().filter(l -> tipo.equals(l.tipo())).toList();
        if (deTipo.isEmpty()) {
            celda(h, f++, 0, "Ninguno en este periodo", etiqueta);
            return f + 1;
        }
        int primera = f;
        for (LineaCategoria l : deTipo) {
            celda(h, f, 0, l.nombre(), texto);
            importe(h, f++, 1, l.importe(), euros);
        }
        celda(h, f, 0, "Total", textoTotal);
        sumaColumna(h, f, 1, primera, f - 1);
        return f + 2;
    }

    private void libroDiario(InformeContable inf) {
        Sheet h = libro.createSheet("Libro diario");
        int[] anchos = {7, 12, 18, 40, 24, 18, 24, 13, 13, 16, 12};
        for (int c = 0; c < anchos.length; c++) {
            h.setColumnWidth(c, anchos[c] * 256);
        }
        cabeceras(h, 0, "Nº", "Fecha", "Tipo", "Concepto", "Categoría", "Cuenta", "Socio", "Ingreso", "Gasto",
            "Cobros, pagos y traspasos", "Justificante");
        h.getRow(0).setHeightInPoints(32);
        h.getRow(0).forEach(c -> {
            CellStyle s = libro.createCellStyle();
            s.cloneStyleFrom(cabecera);
            s.setWrapText(true);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            c.setCellStyle(s);
        });
        int f = 1;
        for (Apunte a : inf.apuntes()) {
            Row fila = h.createRow(f);
            fila.createCell(0).setCellValue(a.numero());
            fila.getCell(0).setCellStyle(numero);
            fila.createCell(1).setCellValue(a.fecha());
            fila.getCell(1).setCellStyle(fecha);
            celda(h, f, 2, a.tipo(), texto);
            celda(h, f, 3, a.concepto(), texto);
            celda(h, f, 4, a.categoria(), texto);
            celda(h, f, 5, a.cuenta(), texto);
            celda(h, f, 6, a.socio(), texto);
            importe(h, f, 7, a.ingreso(), euros);
            importe(h, f, 8, a.gasto(), euros);
            importe(h, f, 9, a.otros(), euros);
            celda(h, f, 10, a.justificante() ? "Sí" : "No", etiqueta);
            f++;
        }
        int ultima = f - 1;
        if (!inf.apuntes().isEmpty()) {
            h.setAutoFilter(new CellRangeAddress(0, ultima, 0, 10));
        }
        for (int c = 0; c <= 10; c++) {
            celda(h, f, c, c == 3 ? "Total (" + inf.apuntes().size() + " apuntes)" : "", textoTotal);
        }
        for (int c = 7; c <= 9; c++) {
            sumaColumna(h, f, c, 1, ultima);
        }
        h.createFreezePane(0, 1);
        h.getPrintSetup().setLandscape(true);
        h.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
        h.setFitToPage(true);
        h.getPrintSetup().setFitWidth((short) 1);
        h.getPrintSetup().setFitHeight((short) 0);
        h.setRepeatingRows(new CellRangeAddress(0, 0, 0, 10));
    }

    private void socios(InformeContable inf) {
        Sheet h = libro.createSheet("Socios");
        h.setColumnWidth(0, 10 * 256);
        h.setColumnWidth(1, 34 * 256);
        h.setColumnWidth(2, 15 * 256);
        h.setColumnWidth(3, 15 * 256);
        celda(h, 0, 0, "Saldos de socios a " + inf.hasta().format(FECHA), seccion);
        cabeceras(h, 2, "Nº socio", "Nombre", "Debe", "Se le debe");
        int f = 3;
        for (LineaSocio s : inf.socios()) {
            Row fila = h.createRow(f);
            if (s.numeroSocio() != null) {
                fila.createCell(0).setCellValue(s.numeroSocio());
                fila.getCell(0).setCellStyle(numero);
            }
            celda(h, f, 1, s.nombre(), texto);
            importe(h, f, s.saldo().signum() > 0 ? 2 : 3, s.saldo().abs(), euros);
            f++;
        }
        if (inf.socios().isEmpty()) {
            celda(h, f++, 1, "Todos los socios están al día", etiqueta);
        }
        celda(h, f, 0, "", textoTotal);
        celda(h, f, 1, "Total", textoTotal);
        sumaColumna(h, f, 2, 3, f - 1);
        sumaColumna(h, f, 3, 3, f - 1);
        h.createFreezePane(0, 3);
    }

    private void acreedores(InformeContable inf) {
        Sheet h = libro.createSheet("Pendientes de pago");
        h.setColumnWidth(0, 13 * 256);
        h.setColumnWidth(1, 40 * 256);
        h.setColumnWidth(2, 26 * 256);
        h.setColumnWidth(3, 15 * 256);
        celda(h, 0, 0, "Pagos pendientes a " + inf.hasta().format(FECHA), seccion);
        cabeceras(h, 2, "Tocaba el", "Concepto", "Categoría", "Importe");
        int f = 3;
        for (InformeContable.LineaAcreedor a : inf.acreedores()) {
            celda(h, f, 0, a.fecha().format(FECHA), texto);
            celda(h, f, 1, a.concepto(), texto);
            celda(h, f, 2, a.categoria(), etiqueta);
            importe(h, f, 3, a.importe(), euros);
            f++;
        }
        if (inf.acreedores().isEmpty()) {
            celda(h, f++, 1, "No hay nada pendiente de pago", etiqueta);
        }
        celda(h, f, 0, "", textoTotal);
        celda(h, f, 1, "Total", textoTotal);
        celda(h, f, 2, "", textoTotal);
        sumaColumna(h, f, 3, 3, f - 1);
        h.createFreezePane(0, 3);
    }

    // ========== AUXILIARES ==========

    private void cabeceras(Sheet h, int f, String... textos) {
        for (int c = 0; c < textos.length; c++) {
            celda(h, f, c, textos[c], cabecera);
        }
    }

    private static Cell crear(Sheet h, int f, int c) {
        Row fila = h.getRow(f) == null ? h.createRow(f) : h.getRow(f);
        return fila.createCell(c);
    }

    private static void celda(Sheet h, int f, int c, String valor, CellStyle estilo) {
        Cell celda = crear(h, f, c);
        if (valor != null) {
            celda.setCellValue(valor);
        }
        celda.setCellStyle(estilo);
    }

    private static void importe(Sheet h, int f, int c, BigDecimal valor, CellStyle estilo) {
        Cell celda = crear(h, f, c);
        if (valor != null) {
            celda.setCellValue(valor.doubleValue());
        }
        celda.setCellStyle(estilo);
    }

    private static void formula(Sheet h, int f, int c, String formula, CellStyle estilo) {
        Cell celda = crear(h, f, c);
        celda.setCellFormula(formula);
        celda.setCellStyle(estilo);
    }

    private void sumaColumna(Sheet h, int f, int c, int desde, int hasta) {
        if (hasta < desde) {
            importe(h, f, c, BigDecimal.ZERO, eurosTotal);
        } else {
            formula(h, f, c, "SUM(" + ref(desde, c) + ":" + ref(hasta, c) + ")", eurosTotal);
        }
    }

    private static String ref(int fila, int columna) {
        return new CellReference(fila, columna).formatAsString();
    }

    private CellStyle estilo(Font fuente) {
        CellStyle s = libro.createCellStyle();
        s.setFont(fuente);
        return s;
    }

    private Font fuente(int puntos, boolean negrita, XSSFColor color) {
        XSSFFont f = libro.createFont();
        f.setFontName("Calibri");
        f.setFontHeightInPoints((short) puntos);
        f.setBold(negrita);
        f.setColor(color);
        return f;
    }

    private static XSSFColor color(int r, int g, int b) {
        return new XSSFColor(new byte[] {(byte) r, (byte) g, (byte) b}, null);
    }
}
