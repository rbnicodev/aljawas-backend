package com.aljawas.backend.payments.service;

import com.aljawas.backend.payments.service.InformeContable.Apunte;
import com.aljawas.backend.payments.service.InformeContable.LineaCategoria;
import com.aljawas.backend.payments.service.InformeContable.LineaCuenta;
import com.aljawas.backend.payments.service.InformeContable.LineaSocio;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.openpdf.text.pdf.draw.LineSeparator;

/** Contabilidad en PDF, lista para imprimir o enviar a la gestoría. */
public final class ExportadorPdf {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");

    private static final Color TINTA = new Color(0x16, 0x14, 0x12);
    private static final Color GRIS = new Color(0x6e, 0x67, 0x5e);
    private static final Color LINEA = new Color(0xdd, 0xd0, 0xb9);
    private static final Color PAPEL = new Color(0xf6, 0xf1, 0xe7);
    private static final Color AZAFRAN = new Color(0xd7, 0x9a, 0x22);
    private static final Color OLIVA = new Color(0x56, 0x73, 0x35);
    private static final Color ALHENA = new Color(0x9b, 0x35, 0x21);

    private final BaseFont normal;
    private final BaseFont negrita;
    private final InformeContable inf;

    private ExportadorPdf(InformeContable inf) throws DocumentException, IOException {
        this.inf = inf;
        normal = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        negrita = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
    }

    public static byte[] generar(InformeContable informe) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try {
            ExportadorPdf e = new ExportadorPdf(informe);
            Document doc = new Document(PageSize.A4, 40, 40, 40, 50);
            PdfWriter writer = PdfWriter.getInstance(doc, salida);
            writer.setPageEvent(e.new Pie());
            doc.addTitle("Contabilidad " + informe.asociacion().nombre());
            doc.addCreator("Aljawas");
            doc.open();
            e.portada(doc);
            e.libroDiario(doc);
            doc.close();
        } catch (DocumentException | IOException ex) {
            throw new UncheckedIOException(new IOException("No se pudo generar el PDF", ex));
        }
        return salida.toByteArray();
    }

    // ========== PORTADA ==========

    private void portada(Document doc) throws DocumentException {
        doc.add(new Paragraph(inf.asociacion().nombre(), fuente(negrita, 20, TINTA)));
        String datos = Stream.of(
                inf.asociacion().nif() == null ? null : "NIF " + inf.asociacion().nif(),
                inf.asociacion().numeroRegistro() == null ? null : "Registro " + inf.asociacion().numeroRegistro(),
                inf.asociacion().domicilio())
            .filter(Objects::nonNull).collect(Collectors.joining("   ·   "));
        if (!datos.isEmpty()) {
            doc.add(new Paragraph(datos, fuente(normal, 9, GRIS)));
        }
        LineSeparator raya = new LineSeparator(2f, 100, AZAFRAN, Element.ALIGN_LEFT, -6);
        doc.add(new Chunk(raya));

        Paragraph periodo = new Paragraph("Contabilidad del " + inf.desde().format(FECHA) + " al "
            + inf.hasta().format(FECHA), fuente(negrita, 13, TINTA));
        periodo.setSpacingBefore(16);
        doc.add(periodo);
        doc.add(new Paragraph("Generado el " + inf.generado().format(FECHA_HORA)
            + (inf.generadoPor() == null ? "" : " por " + inf.generadoPor()), fuente(normal, 9, GRIS)));

        doc.add(cifras());

        titulo(doc, "Ingresos por categoría");
        doc.add(categorias("INGRESO", inf.ingresos()));
        titulo(doc, "Gastos por categoría");
        doc.add(categorias("GASTO", inf.gastos()));

        titulo(doc, "Dinero en cuentas");
        doc.add(cuentas());

        titulo(doc, "Situación a " + inf.hasta().format(FECHA));
        doc.add(balance());
        Paragraph nota = new Paragraph("Criterio de devengo: los gastos fijos cuentan en el mes que tocaban, aunque se "
            + "paguen después.", fuente(normal, 8, GRIS));
        nota.setSpacingBefore(4);
        doc.add(nota);

        titulo(doc, "Socios a " + inf.hasta().format(FECHA));
        doc.add(socios());

        titulo(doc, "Pagos pendientes a " + inf.hasta().format(FECHA));
        doc.add(acreedores());
    }

    /** Lo que tiene la asociación, lo que debe y la diferencia (patrimonio neto). */
    private PdfPTable balance() {
        PdfPTable t = tabla(new float[] {7, 2});
        // El balance se lee de un vistazo: si no cabe entero, pasa a la página siguiente
        t.setKeepTogether(true);
        t.addCell(total("Lo que tiene la asociación", 2));
        t.addCell(texto("Dinero en cuentas"));
        t.addCell(dato(euros(inf.dineroFinal()), TINTA));
        t.addCell(texto("Le deben los socios"));
        t.addCell(dato(euros(inf.debenSocios()), TINTA));
        t.addCell(total("Total", 1));
        t.addCell(totalImporte(inf.activo()));
        t.addCell(total("Lo que debe", 2));
        t.addCell(texto("A socios"));
        t.addCell(dato(euros(inf.seDebeASocios()), TINTA));
        t.addCell(texto("Pagos pendientes (acreedores)"));
        t.addCell(dato(euros(inf.pendienteDePago()), TINTA));
        t.addCell(total("Total", 1));
        t.addCell(totalImporte(inf.pasivo()));
        PdfPCell rotulo = celda(new Phrase("Patrimonio neto", fuente(negrita, 10, Color.WHITE)));
        rotulo.setBackgroundColor(TINTA);
        t.addCell(rotulo);
        PdfPCell valor = celda(new Phrase(euros(inf.patrimonio()), fuente(negrita, 10, Color.WHITE)));
        valor.setBackgroundColor(TINTA);
        valor.setHorizontalAlignment(Element.ALIGN_RIGHT);
        t.addCell(valor);
        return t;
    }

    private PdfPTable acreedores() {
        PdfPTable t = tabla(new float[] {1.6f, 5, 3, 2});
        cabeceras(t, "Tocaba el", "Concepto", "Categoría", "Importe");
        if (inf.acreedores().isEmpty()) {
            t.addCell(vacia("No hay nada pendiente de pago", 4));
        }
        for (InformeContable.LineaAcreedor a : inf.acreedores()) {
            t.addCell(dato(a.fecha().format(FECHA), GRIS, Element.ALIGN_LEFT));
            t.addCell(texto(a.concepto()));
            t.addCell(texto(a.categoria()));
            t.addCell(dato(euros(a.importe()), TINTA));
        }
        t.addCell(total("Total", 3));
        t.addCell(totalImporte(inf.pendienteDePago()));
        return t;
    }

    private PdfPTable cifras() {
        PdfPTable t = new PdfPTable(3);
        t.setWidthPercentage(100);
        t.setSpacingBefore(14);
        boolean deficit = inf.resultado().signum() < 0;
        t.addCell(cifra("Ingresos", inf.ingresos(), TINTA, PAPEL));
        t.addCell(cifra("Gastos", inf.gastos(), TINTA, PAPEL));
        t.addCell(cifra(deficit ? "Déficit" : "Superávit", inf.resultado().abs(), Color.WHITE, deficit ? ALHENA : OLIVA));
        return t;
    }

    private PdfPCell cifra(String rotulo, BigDecimal importe, Color texto, Color fondo) {
        Phrase p = new Phrase();
        p.add(new Chunk(rotulo.toUpperCase() + "\n", fuente(negrita, 8, texto.equals(TINTA) ? GRIS : texto)));
        p.add(new Chunk(euros(importe), fuente(negrita, 16, texto)));
        PdfPCell c = new PdfPCell(p);
        c.setBackgroundColor(fondo);
        c.setBorderColor(Color.WHITE);
        c.setBorderWidth(3);
        c.setPadding(10);
        c.setLeading(0, 1.3f);
        return c;
    }

    private PdfPTable categorias(String tipo, BigDecimal total) {
        List<LineaCategoria> lineas = inf.categorias().stream().filter(l -> tipo.equals(l.tipo())).toList();
        PdfPTable t = tabla(new float[] {6, 1.4f, 2});
        if (lineas.isEmpty()) {
            t.addCell(vacia("Ninguno en este periodo", 3));
            return t;
        }
        for (LineaCategoria l : lineas) {
            t.addCell(texto(l.nombre()));
            t.addCell(dato(porcentaje(l.importe(), total), GRIS));
            t.addCell(dato(euros(l.importe()), TINTA));
        }
        t.addCell(total("Total", 2));
        t.addCell(totalImporte(total));
        return t;
    }

    private PdfPTable cuentas() {
        PdfPTable t = tabla(new float[] {3.4f, 2, 2, 2, 2});
        cabeceras(t, "Cuenta", "Al empezar", "Entradas", "Salidas", "Al acabar");
        for (LineaCuenta c : inf.cuentas()) {
            String tipo = InformeContable.nombreTipoCuenta(c.tipo());
            t.addCell(texto(c.nombre(), tipo.equalsIgnoreCase(c.nombre()) ? null : tipo));
            t.addCell(dato(euros(c.saldoInicial()), TINTA));
            t.addCell(dato(c.entradas().signum() == 0 ? "" : "+" + euros(c.entradas()), OLIVA));
            t.addCell(dato(c.salidas().signum() == 0 ? "" : "-" + euros(c.salidas()), ALHENA));
            t.addCell(dato(euros(c.saldoFinal()), TINTA));
        }
        t.addCell(total("Total", 1));
        t.addCell(totalImporte(inf.dineroInicial()));
        t.addCell(total("", 2));
        t.addCell(totalImporte(inf.dineroFinal()));
        return t;
    }

    private PdfPTable socios() {
        PdfPTable t = tabla(new float[] {1, 5, 2, 2});
        cabeceras(t, "Nº", "Socio", "Debe", "Se le debe");
        if (inf.socios().isEmpty()) {
            t.addCell(vacia("Todos los socios están al día", 4));
        }
        for (LineaSocio s : inf.socios()) {
            t.addCell(dato(s.numeroSocio() == null ? "" : s.numeroSocio().toString(), GRIS, Element.ALIGN_LEFT));
            t.addCell(texto(s.nombre()));
            t.addCell(dato(s.saldo().signum() > 0 ? euros(s.saldo()) : "", TINTA));
            t.addCell(dato(s.saldo().signum() < 0 ? euros(s.saldo().negate()) : "", TINTA));
        }
        t.addCell(total("Total", 2));
        t.addCell(totalImporte(inf.debenSocios()));
        t.addCell(totalImporte(inf.seDebeASocios()));
        return t;
    }

    // ========== LIBRO DIARIO ==========

    private void libroDiario(Document doc) throws DocumentException {
        Paragraph rotulo = new Paragraph("Libro diario", fuente(negrita, 15, TINTA));
        rotulo.setSpacingBefore(24);
        doc.add(rotulo);
        doc.add(new Paragraph(inf.apuntes().size() + (inf.apuntes().size() == 1 ? " apunte" : " apuntes")
            + " confirmados del " + inf.desde().format(FECHA) + " al " + inf.hasta().format(FECHA)
            + ". \"Otros\" es dinero que se mueve sin ser ingreso ni gasto: cobros y pagos a socios y traspasos.",
            fuente(normal, 8, GRIS)));

        PdfPTable t = tabla(new float[] {1.55f, 5.6f, 2.2f, 1.6f, 1.6f, 1.6f});
        t.setSpacingBefore(10);
        cabeceras(t, "Fecha", "Concepto", "Cuenta", "Ingreso", "Gasto", "Otros");
        t.setHeaderRows(1);
        if (inf.apuntes().isEmpty()) {
            t.addCell(vacia("No hay apuntes en este periodo", 6));
        }
        BigDecimal otros = BigDecimal.ZERO;
        for (Apunte a : inf.apuntes()) {
            t.addCell(texto(a.fecha().format(FECHA), "Nº " + a.numero()));
            String detalle = Stream.of(a.tipo(), a.categoria(), a.socio(), a.justificante() ? null : sinJustificante(a))
                .filter(Objects::nonNull).collect(Collectors.joining(" · "));
            t.addCell(texto(a.concepto(), detalle));
            t.addCell(texto(a.cuenta() == null ? "" : a.cuenta().replace("→", "»")));
            t.addCell(dato(a.ingreso() == null ? "" : euros(a.ingreso()), TINTA));
            t.addCell(dato(a.gasto() == null ? "" : euros(a.gasto()), TINTA));
            t.addCell(dato(a.otros() == null ? "" : euros(a.otros()), GRIS));
            if (a.otros() != null) {
                otros = otros.add(a.otros());
            }
        }
        t.addCell(total("Total", 3));
        t.addCell(totalImporte(inf.ingresos()));
        t.addCell(totalImporte(inf.gastos()));
        t.addCell(totalImporte(otros));
        doc.add(t);
    }

    /** Solo se avisa en los gastos, que es donde la gestoría pide el ticket o la factura. */
    private static String sinJustificante(Apunte a) {
        return a.gasto() != null ? "sin justificante" : null;
    }

    // ========== PIE DE PÁGINA ==========

    private final class Pie extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            Rectangle pagina = document.getPageSize();
            float y = 28;
            cb.setColorStroke(LINEA);
            cb.setLineWidth(0.5f);
            cb.moveTo(document.left(), y + 12);
            cb.lineTo(document.right(), y + 12);
            cb.stroke();
            Font f = fuente(normal, 8, GRIS);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(inf.asociacion().nombre() + " · Contabilidad del "
                + inf.desde().format(FECHA) + " al " + inf.hasta().format(FECHA), f), document.left(), y, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, new Phrase("Página " + writer.getPageNumber(), f),
                pagina.getWidth() - document.rightMargin(), y, 0);
        }
    }

    // ========== AUXILIARES ==========

    private void titulo(Document doc, String texto) throws DocumentException {
        Paragraph p = new Paragraph(texto, fuente(negrita, 11, TINTA));
        p.setSpacingBefore(16);
        p.setSpacingAfter(4);
        doc.add(p);
    }

    private static PdfPTable tabla(float[] anchos) {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        // Cada apunte entero en una página: si no cabe, pasa a la siguiente
        t.setSplitRows(false);
        return t;
    }

    private void cabeceras(PdfPTable t, String... textos) {
        for (int i = 0; i < textos.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(textos[i], fuente(negrita, 8, Color.WHITE)));
            c.setBackgroundColor(TINTA);
            c.setBorder(Rectangle.NO_BORDER);
            c.setPadding(5);
            c.setHorizontalAlignment(esImporte(textos[i]) ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            t.addCell(c);
        }
    }

    private static boolean esImporte(String cabecera) {
        return List.of("Al empezar", "Entradas", "Salidas", "Al acabar", "Debe", "Se le debe", "Ingreso", "Gasto", "Otros",
                "Importe")
            .contains(cabecera);
    }

    private PdfPCell texto(String principal) {
        return texto(principal, null);
    }

    private PdfPCell texto(String principal, String detalle) {
        Phrase p = new Phrase();
        p.add(new Chunk(principal == null ? "" : principal, fuente(normal, 9, TINTA)));
        if (detalle != null && !detalle.isEmpty()) {
            p.add(new Chunk("\n" + detalle, fuente(normal, 7, GRIS)));
        }
        return celda(p);
    }

    private PdfPCell dato(String valor, Color color) {
        return dato(valor, color, Element.ALIGN_RIGHT);
    }

    private PdfPCell dato(String valor, Color color, int alineacion) {
        PdfPCell c = celda(new Phrase(valor, fuente(normal, 9, color)));
        c.setHorizontalAlignment(alineacion);
        return c;
    }

    private PdfPCell vacia(String texto, int columnas) {
        PdfPCell c = celda(new Phrase(texto, fuente(normal, 9, GRIS)));
        c.setColspan(columnas);
        return c;
    }

    private PdfPCell total(String texto, int columnas) {
        PdfPCell c = celda(new Phrase(texto, fuente(negrita, 9, TINTA)));
        c.setColspan(columnas);
        c.setBackgroundColor(PAPEL);
        return c;
    }

    private PdfPCell totalImporte(BigDecimal importe) {
        PdfPCell c = total(euros(importe), 1);
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return c;
    }

    private static PdfPCell celda(Phrase p) {
        PdfPCell c = new PdfPCell(p);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(LINEA);
        c.setBorderWidth(0.5f);
        c.setPaddingTop(4);
        c.setPaddingBottom(5);
        c.setPaddingLeft(5);
        c.setPaddingRight(5);
        c.setVerticalAlignment(Element.ALIGN_TOP);
        c.setLeading(0, 1.25f);
        return c;
    }

    private static Font fuente(BaseFont base, float puntos, Color color) {
        return new Font(base, puntos, Font.NORMAL, color);
    }

    static String euros(BigDecimal importe) {
        DecimalFormatSymbols s = new DecimalFormatSymbols();
        s.setDecimalSeparator(',');
        s.setGroupingSeparator('.');
        s.setMinusSign('-');
        return new DecimalFormat("#,##0.00", s).format(importe) + " €";
    }

    private static String porcentaje(BigDecimal parte, BigDecimal total) {
        if (total.signum() == 0) {
            return "";
        }
        return parte.multiply(BigDecimal.valueOf(100)).divide(total, 0, java.math.RoundingMode.HALF_UP) + " %";
    }
}
