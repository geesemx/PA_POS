package mx.com.bienestarpos.config;

import java.math.BigDecimal;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.List;

/** Reproducible starter catalog: seeded rows are keyed by stable internal codes. */
public final class CatalogSeed {
    private static final List<Family> FAMILIES = List.of(
        f("Abarrotes","Granos y semillas","Aceites y básicos","Arroz,Frijol negro,Lenteja,Garbanzo,Azúcar estándar,Harina de maíz,Harina de trigo,Aceite vegetal,Sal yodada,Pasta de sopa",18,10),
        f("Bebidas","Jugos y néctares","Café y té","Jugo de naranja,Néctar de mango,Café soluble,Café molido,Té de manzanilla,Té verde,Leche saborizada,Bebida de soya,Chocolate en polvo,Concentrado de fruta",24,14),
        f("Refrescos","Colas","Sabores","Refresco de cola,Refresco de naranja,Refresco de limón,Refresco de manzana,Refresco de toronja,Agua tónica,Refresco de sangría,Refresco de uva,Refresco de mandarina,Refresco sin azúcar",14,8),
        f("Agua","Agua natural","Agua mineral","Agua purificada,Agua mineral,Agua alcalina,Agua de manantial,Agua con gas,Agua para bebé,Agua deportiva,Agua sabor limón,Agua sabor jamaica,Agua sabor pepino",7,4),
        f("Lácteos","Leches","Quesos y cremas","Leche entera,Leche deslactosada,Leche semidescremada,Yogur natural,Yogur de fresa,Queso panela,Queso Oaxaca,Queso manchego,Crema ácida,Mantequilla",20,12),
        f("Carnes frías","Jamones","Salchichas","Jamón de pavo,Jamón cocido,Jamón Virginia,Salchicha de pavo,Salchicha viena,Chorizo,Longaniza,Tocino,Salami,Mortadela",35,20),
        f("Panadería","Pan de caja","Pan dulce","Pan blanco de caja,Pan integral de caja,Pan para hot dog,Pan para hamburguesa,Telera, bolillo empaquetado,Concha empaquetada,Cuernito empaquetado,Pan tostado,Galleta salada,Roles glaseados",22,13),
        f("Botanas","Papas y frituras","Semillas y nueces","Papas con sal,Totopos,Chicharrón de harina,Cacahuate japonés,Cacahuate enchilado,Semillas de calabaza,Palomitas naturales,Palomitas mantequilla,Nachos de maíz,Mezcla de semillas",13,7),
        f("Dulces","Caramelos","Gomitas y malvaviscos","Caramelo de leche,Paleta de caramelo,Paleta enchilada,Gomitas de frutas,Gomitas enchiladas,Malvaviscos,Chicle de menta,Chicle de frutas,Pastillas de menta,Barra de tamarindo",10,5),
        f("Chocolates","Chocolate en barra","Chocolate para mesa","Chocolate con leche,Chocolate amargo,Chocolate con almendra,Chocolate con cacahuate,Chocolate blanco,Chocolate relleno,Chocolate para mesa,Cocoa para repostería,Trufa de chocolate,Mini chocolates",16,9),
        f("Cereales","Cereal infantil","Avena y granola","Hojuelas de maíz,Cereal de chocolate,Cereal de miel,Avena tradicional,Avena instantánea,Granola con miel,Granola con arándano,Amaranto inflado,Barra de cereal,Salvado de trigo",25,14),
        f("Enlatados","Verduras y legumbres","Atún y chiles","Atún en agua,Atún en aceite,Sardina en tomate,Frijoles bayos,Frijoles negros,Elote en grano,Chícharos en lata,Champiñones en lata,Chiles jalapeños,Ensalada de verduras",18,10),
        f("Limpieza del hogar","Detergentes","Cuidado de superficies","Detergente en polvo,Detergente líquido,Jabón para ropa,Suavizante de telas,Cloro doméstico,Limpiador multiusos,Limpiavidrios,Desengrasante,Limpiador de pisos,Esponja para trastes",20,12),
        f("Higiene personal","Jabones y baño","Cuidado corporal","Jabón de tocador,Shampoo familiar,Acondicionador,Desodorante aerosol,Desodorante barra,Crema corporal,Toallas húmedas,Papel higiénico,Toalla sanitaria,Algodón",17,10),
        f("Cuidado oral","Cepillos dentales","Pastas y enjuagues","Pasta dental menta,Pasta dental infantil,Cepillo dental suave,Cepillo dental medio,Hilo dental,Enjuague bucal,Limpiador de lengua,Repuesto de cepillo,Pasta dental blanqueadora,Tabletas limpiadoras",22,13),
        f("Mascotas","Alimento para perro","Alimento para gato","Croquetas para perro adulto,Croquetas para cachorro,Alimento húmedo para perro,Croquetas para gato adulto,Croquetas para gatito,Alimento húmedo para gato,Arena para gato,Premios para perro,Premios para gato,Shampoo para mascotas",32,19),
        f("Congelados","Verduras congeladas","Helados y preparados","Verduras mixtas congeladas,Elote congelado,Espinaca congelada,Papas a la francesa,Nuggets de pollo,Filete de pescado,Hamburguesa de res,Pizza individual,Helado de vainilla,Paleta de agua",28,16),
        f("Frutas","Fruta fresca","Fruta preparada","Manzana roja,Manzana verde,Plátano, naranja,Mandarina,Limón,Guayaba,Papaya,Piña,Mango,Fruta deshidratada",12,7),
        f("Verduras","Verdura fresca","Hierbas y hortalizas","Jitomate,Tomate verde,Cebolla blanca,Papa,Chile serrano,Zanahoria,Calabacita,Pepino,Lechuga,Aguacate,Cilantro",10,6),
        f("Papelería y artículos varios","Papelería","Desechables y varios","Cuaderno profesional,Lápiz de grafito,Bolígrafo azul,Marcador permanente,Goma blanca,Sacapuntas,Servilletas desechables,Vaso desechable,Bolsa para basura,Pilas alcalinas",8,5)
    );

    private CatalogSeed() { }

    public static void seed(Connection connection) throws SQLException {
        seed(connection, Path.of(System.getProperty("bienestarpos.data.dir", "data")));
    }

    public static void seed(Connection connection, Path dataRoot) throws SQLException {
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            Path normalizedRoot = dataRoot.toAbsolutePath().normalize();
            Path realCsv = normalizedRoot.resolve("productos_reales").resolve("productos_reales.csv");
            if (Files.isRegularFile(realCsv) && seedRealCatalog(connection, normalizedRoot, realCsv)) {
                connection.commit();
                return;
            }
            Path imageDirectory = normalizedRoot.resolve("images").resolve("catalog");
            Files.createDirectories(imageDirectory);
            int seq = 1;
            for (int categoryIndex = 0; categoryIndex < FAMILIES.size(); categoryIndex++) {
                Family family = FAMILIES.get(categoryIndex);
                writeCategoryImage(imageDirectory.resolve(String.format("category-%02d.png", categoryIndex + 1)), family.category(), categoryIndex);
                long categoryId = upsertCategory(connection, family.category());
                long subA = upsertSubcategory(connection, categoryId, family.subA());
                long subB = upsertSubcategory(connection, categoryId, family.subB());
                String[] names = family.names().split(",");
                for (int i = 0; i < 20; i++, seq++) {
                    String name = names[i % names.length] + pack(i / names.length, family.category());
                    BigDecimal purchase = BigDecimal.valueOf(family.baseCost() + (i % 5) * 2L);
                    BigDecimal sale = purchase.multiply(BigDecimal.valueOf(125)).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
                    String code = String.format("CAT9A-%02d-%02d", categoryIndex + 1, i + 1);
                    String barcode = String.format("200%010d", seq);
                    try (var ps = connection.prepareStatement("""
                            INSERT INTO product(internal_code,barcode,name,description,category_id,subcategory_id,purchase_price,sale_price,stock,minimum_stock,unit,image_path,active)
                            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,1)
                            ON CONFLICT(internal_code) DO UPDATE SET image_path=COALESCE(product.image_path,excluded.image_path)
                            """)) {
                        ps.setString(1, code); ps.setString(2, barcode); ps.setString(3, name);
                        ps.setString(4, "Artículo de catálogo inicial; precio estimado de referencia en MXN.");
                        ps.setLong(5, categoryId); ps.setLong(6, i % 2 == 0 ? subA : subB);
                        ps.setBigDecimal(7, purchase); ps.setBigDecimal(8, sale);
                        ps.setBigDecimal(9, BigDecimal.valueOf(8 + (i % 13)));
                        ps.setBigDecimal(10, BigDecimal.valueOf(family.minimum())); ps.setString(11, family.unit());
                        ps.setString(12, dataRoot.toAbsolutePath().normalize().relativize(imageDirectory.resolve(String.format("category-%02d.png", categoryIndex + 1))).toString().replace('\\','/'));
                        ps.executeUpdate();
                    }
                }
            }
            connection.commit();
        } catch (IOException e) {
            connection.rollback(); throw new SQLException("No se pudieron generar las imágenes locales de catálogo.", e);
        } catch (SQLException | RuntimeException e) {
            connection.rollback(); throw e;
        } finally { connection.setAutoCommit(autoCommit); }
    }

    private static boolean seedRealCatalog(Connection connection, Path dataRoot, Path csvPath) throws IOException, SQLException {
        List<String> lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8);
        if (lines.size() <= 1) return false;
        Path imagesDir = dataRoot.resolve("productos_reales").resolve("images");
        int count = 0;
        for (int lineIdx = 1; lineIdx < lines.size() && count < 400; lineIdx++) {
            String line = lines.get(lineIdx);
            if (line == null || line.isBlank()) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() < 8) continue;

            String barcode = cols.get(1).trim();
            String name = cols.get(2).trim();
            String brand = cols.get(3).trim();
            String categoryName = cols.get(5).isBlank() ? "Abarrotes" : cols.get(5).trim();
            String imageFile = cols.get(6).trim();
            if (barcode.isBlank() || name.isBlank() || !Files.isRegularFile(imagesDir.resolve(imageFile))) continue;

            long categoryId = upsertCategory(connection, categoryName);
            long subcategoryId = upsertSubcategory(connection, categoryId, brand.isBlank() ? "General" : brand);
            String code = String.format("CAT9A-%02d-%02d", (count / 20) + 1, (count % 20) + 1);
            BigDecimal purchase = BigDecimal.valueOf(12 + (count % 14) * 3L);
            BigDecimal sale = purchase.multiply(BigDecimal.valueOf(130)).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
            String description = brand.isBlank() ? "Producto de catálogo real (MX)." : "Marca: " + brand + " · Catálogo real (MX).";
            String relativeImage = "productos_reales/images/" + imageFile;

            try (var ps = connection.prepareStatement("""
                    INSERT INTO product(internal_code,barcode,name,description,category_id,subcategory_id,purchase_price,sale_price,stock,minimum_stock,unit,image_path,active)
                    VALUES(?,?,?,?,?,?,?,?,?,?,?,?,1)
                    ON CONFLICT(internal_code) DO UPDATE SET
                        barcode=excluded.barcode,
                        name=excluded.name,
                        description=excluded.description,
                        category_id=excluded.category_id,
                        subcategory_id=excluded.subcategory_id,
                        image_path=excluded.image_path
                    """)) {
                ps.setString(1, code);
                ps.setString(2, barcode);
                ps.setString(3, name);
                ps.setString(4, description);
                ps.setLong(5, categoryId);
                ps.setLong(6, subcategoryId);
                ps.setBigDecimal(7, purchase);
                ps.setBigDecimal(8, sale);
                ps.setBigDecimal(9, BigDecimal.valueOf(12 + (count % 19)));
                ps.setBigDecimal(10, BigDecimal.valueOf(6));
                ps.setString(11, "Pieza");
                ps.setString(12, relativeImage);
                ps.executeUpdate();
            }
            count++;
        }
        return count > 0;
    }

    private static List<String> parseCsvLine(String line) {
        if (!line.isEmpty() && line.charAt(0) == '\uFEFF') line = line.substring(1);
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else if (c == '"') inQuotes = false;
                else cur.append(c);
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }

    private static void writeCategoryImage(Path path, String category, int index) throws IOException {
        BufferedImage image = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            Color[] palette = {new Color(232,241,255),new Color(231,247,239),new Color(255,239,224),new Color(225,245,250)};
            Color background = palette[index % palette.length];
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(background); g.fillRect(0,0,640,400);
            g.setColor(new Color(255,255,255,210)); g.fillRoundRect(50,45,540,310,34,34);
            g.setColor(new Color(37,99,235)); g.fillRoundRect(100,105,145,190,24,24);
            g.setColor(new Color(255,255,255)); g.fillRoundRect(122,130,101,135,14,14);
            g.setColor(new Color(22,163,74)); g.fillOval(300,120,135,135);
            g.setColor(new Color(245,158,11)); g.fillOval(390,180,100,100);
            g.setColor(new Color(30,41,59)); g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,25));
            String label = category.length() > 28 ? category.substring(0,27) + "…" : category;
            g.drawString(label, 275, 315);
            g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,14)); g.setColor(new Color(100,116,139));
            g.drawString("Imagen ilustrativa compartida por categoría", 275, 340);
        } finally { g.dispose(); }
        if (!ImageIO.write(image,"png",path.toFile())) throw new IOException("No se pudo escribir la imagen local de " + category);
    }

    private static long upsertCategory(Connection c, String name) throws SQLException {
        try (var ps = c.prepareStatement("INSERT INTO category(name,description,active) VALUES(?,?,1) ON CONFLICT(name) DO NOTHING")) {
            ps.setString(1,name); ps.setString(2,"Categoría de catálogo base"); ps.executeUpdate();
        }
        try (var ps = c.prepareStatement("SELECT id FROM category WHERE name=?")) { ps.setString(1,name); try(var rs=ps.executeQuery()){rs.next(); return rs.getLong(1);} }
    }
    private static long upsertSubcategory(Connection c,long categoryId,String name)throws SQLException{
        try(var ps=c.prepareStatement("INSERT INTO subcategory(category_id,name,description,active) VALUES(?,?,?,1) ON CONFLICT(category_id,name) DO NOTHING")){ps.setLong(1,categoryId);ps.setString(2,name);ps.setString(3,"Subcategoría de catálogo base");ps.executeUpdate();}
        try(var ps=c.prepareStatement("SELECT id FROM subcategory WHERE category_id=? AND name=?")){ps.setLong(1,categoryId);ps.setString(2,name);try(var rs=ps.executeQuery()){rs.next();return rs.getLong(1);}}
    }
    private static String pack(int variant,String category){
        if (category.equals("Frutas") || category.equals("Verduras")) return variant == 0 ? " (selección A)" : " (selección B)";
        return variant == 0 ? " 250 g" : " 500 g";
    }
    private static Family f(String category,String a,String b,String names,int cost,int minimum){return new Family(category,a,b,names,cost,minimum,unit(category));}
    private static String unit(String category){return switch(category){case "Frutas","Verduras"->"kg";case "Limpieza del hogar"->"Pieza";default->"Pieza";};}
    private record Family(String category,String subA,String subB,String names,int baseCost,int minimum,String unit){}
}
