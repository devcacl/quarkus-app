package com.usta;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Store: todo el monolito en una sola clase.
 *
 * Rutas:
 *   GET  /                  lista de videojuegos
 *   GET  /new               formulario para crear · POST /new guarda
 *   GET  /edit?codigo=      formulario para editar · POST /edit actualiza
 *   GET  /delete?codigo=    elimina un videojuego
 *
 * Sin base de datos y sin tests.
 */
@ApplicationScoped
@Path("/")
public class Store {

    /**
     * Entidad: POJO con atributos privados,
     * constructor y getters/setters.
     *
     * El código no tiene setter porque
     * es el identificador del videojuego.
     */
    public static class Videogame {

        private String code;
        private String title;
        private String gender;
        private double price;
        private int stock;

        public Videogame(
                String code,
                String title,
                String gender,
                double price,
                int stock) {

            this.code = code;
            this.title = title;
            this.gender = gender;
            this.price = price;
            this.stock = stock;
        }

        public String getCode() {
            return code;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getGender() {
            return gender;
        }

        public void setGender(String gender) {
            this.gender = gender;
        }

        public double getPrice() {
            return price;
        }

        public void setPrice(double price) {
            this.price = price;
        }

        public int getStock() {
            return stock;
        }

        public void setStock(int stock) {
            this.stock = stock;
        }
    }

    // Lista en memoria:
    // se pierde al reiniciar el servidor.
    private final List<Videogame> inventory = new ArrayList<>();

    private static final NumberFormat CURRENCY =
            NumberFormat.getNumberInstance(
                    new Locale("es", "CO")
            );

    // ------------------------------------------------------------------
    // Rutas
    // ------------------------------------------------------------------

    /**
     * Página principal:
     * mensaje, botón para crear y tabla de videojuegos.
     */
    @GET
    @Produces(MediaType.TEXT_HTML)
    public String list(@QueryParam("msg") String msg) {

        String body = """
                <h2>Lista de videojuegos</h2>
                %s

                <table>
                    <thead>
                        <tr>
                            <th>Código</th>
                            <th>Título</th>
                            <th>Género</th>
                            <th>Precio</th>
                            <th>Stock</th>
                            <th>Acciones</th>
                        </tr>
                    </thead>

                    <tbody>
                        %s
                    </tbody>
                </table>

                <p class="form-acciones">
                    <a class="btn btn-primario" href="/new">
                        Agregar videojuego
                    </a>
                </p>
                """.formatted(
                message(msg),
                tableRows()
        );

        return page("Inventario", body);
    }

    /**
     * Formulario para crear:
     * se envía a POST /new.
     */
    @GET
    @Path("/new")
    @Produces(MediaType.TEXT_HTML)
    public String createForm() {

        String body = """
                <h2>Agregar videojuego</h2>

                <form method="post" action="/new">
                    %s

                    <p class="form-acciones">
                        <button
                            class="btn btn-primario"
                            type="submit">
                            Guardar
                        </button>

                        <a class="btn" href="/">
                            Volver
                        </a>
                    </p>
                </form>
                """.formatted(
                fields(null)
        );

        return page("Agregar videojuego", body);
    }

    /**
     * Formulario para editar:
     * se envía a POST /edit.
     *
     * Si el código no existe,
     * redirige a la lista.
     */
    @GET
    @Path("/edit")
    @Produces(MediaType.TEXT_HTML)
    public Response editForm(
            @QueryParam("codigo") String code) {

        Videogame videogame = findByCode(code);

        if (videogame == null) {
            return redirect(
                    "Videojuego " + code + " no encontrado."
            );
        }

        // El código viaja oculto porque
        // no se puede editar.
        String fields =
                "<input type=\"hidden\" name=\"code\" value=\""
                        + videogame.getCode()
                        + "\"/>"
                        + fields(videogame);

        String body = """
                <h2>Editar videojuego %s</h2>

                <form method="post" action="/edit">
                    %s

                    <p class="form-acciones">
                        <button
                            class="btn btn-primario"
                            type="submit">
                            Guardar cambios
                        </button>

                        <a class="btn" href="/">
                            Volver
                        </a>
                    </p>
                </form>
                """.formatted(
                videogame.getCode(),
                fields
        );

        return Response
                .ok(page("Editar videojuego", body))
                .build();
    }

    // ------------------------------------------------------------------
    // Crear
    // ------------------------------------------------------------------

    /**
     * Guarda un nuevo videojuego.
     */
    @POST
    @Path("/new")
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    public Response create(
            @FormParam("code") String code,
            @FormParam("title") String title,
            @FormParam("gender") String gender,
            @FormParam("price") String price,
            @FormParam("stock") String stock) {

        if (exists(code)) {
            return redirect(
                    "El código " + code + " ya existe."
            );
        }

        Double validPrice = validPrice(price);
        Integer validStock = validStock(stock);

        if (validPrice == null || validStock == null) {
            return redirect(
                    "Precio y stock deben ser números válidos (>= 0)."
            );
        }

        inventory.add(
                new Videogame(
                        code,
                        title,
                        gender,
                        validPrice,
                        validStock
                )
        );

        return redirect(
                "Videojuego " + code + " agregado."
        );
    }

    // ------------------------------------------------------------------
    // Actualizar
    // ------------------------------------------------------------------

    /**
     * Actualiza un videojuego existente.
     */
    @POST
    @Path("/edit")
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    public Response update(
            @FormParam("code") String code,
            @FormParam("title") String title,
            @FormParam("gender") String gender,
            @FormParam("price") String price,
            @FormParam("stock") String stock) {

        Videogame videogame = findByCode(code);

        if (videogame == null) {
            return redirect(
                    "Videojuego " + code + " no encontrado."
            );
        }

        Double validPrice = validPrice(price);
        Integer validStock = validStock(stock);

        if (validPrice == null || validStock == null) {
            return redirect(
                    "Precio y stock deben ser números válidos (>= 0)."
            );
        }

        videogame.setTitle(title);
        videogame.setGender(gender);
        videogame.setPrice(validPrice);
        videogame.setStock(validStock);

        return redirect(
                "Videojuego " + code + " actualizado."
        );
    }

    // ------------------------------------------------------------------
    // Eliminar
    // ------------------------------------------------------------------

    /**
     * Elimina un videojuego por su código.
     */
    @GET
    @Path("/delete")
    public Response delete(
            @QueryParam("codigo") String code) {

        if (inventory.removeIf(
                p -> p.getCode().equals(code))) {

            return redirect(
                    "Videojuego " + code + " eliminado."
            );
        }

        return redirect(
                "Videojuego " + code + " no encontrado."
        );
    }

    // ------------------------------------------------------------------
    // Métodos auxiliares
    // ------------------------------------------------------------------

    private boolean exists(String code) {

        return inventory.stream()
                .anyMatch(
                        p -> p.getCode().equals(code)
                );
    }

    private Videogame findByCode(String code) {

        return inventory.stream()
                .filter(
                        p -> p.getCode().equals(code)
                )
                .findFirst()
                .orElse(null);
    }

    // null si no es un número
    // o si es negativo.
    private Double validPrice(String value) {

        try {

            double price = Double.parseDouble(
                    value.trim()
            );

            return price >= 0 ? price : null;

        } catch (NumberFormatException |
                 NullPointerException e) {

            return null;
        }
    }

    private Integer validStock(String value) {

        try {

            int stock = Integer.parseInt(
                    value.trim()
            );

            return stock >= 0 ? stock : null;

        } catch (NumberFormatException |
                 NullPointerException e) {

            return null;
        }
    }

    /**
     * 303 See Other hacia la lista
     * con el mensaje en ?msg=.
     *
     * Patrón POST-Redirect-GET:
     * evita reenviar el formulario.
     */
    private Response redirect(String msg) {

        return Response.seeOther(
                UriBuilder
                        .fromPath("/")
                        .queryParam("msg", msg)
                        .build()
        ).build();
    }

    private String message(String msg) {

        return (msg == null || msg.isBlank())
                ? ""
                : "<p class=\"msg\">" + msg + "</p>";
    }

    private String tableRows() {

        return inventory.stream()
                .map(this::videogameRow)
                .collect(Collectors.joining());
    }

    private String videogameRow(Videogame v) {

        return "<tr>"
                + "<td>" + v.getCode() + "</td>"
                + "<td>" + v.getTitle() + "</td>"
                + "<td>" + v.getGender() + "</td>"
                + "<td>" + formatPrice(v.getPrice()) + "</td>"
                + "<td>" + v.getStock() + "</td>"

                + "<td class=\"acciones\">"

                + "<a class=\"btn\" href=\"/edit?codigo="
                + encode(v.getCode())
                + "\">Editar</a> "

                + "<a class=\"btn\" href=\"/delete?codigo="
                + encode(v.getCode())
                + "\" onclick=\"return confirm('¿Eliminar "
                + v.getTitle()
                + "?')\">Eliminar</a>"

                + "</td>"

                + "</tr>";
    }

    private String formatPrice(double value) {

        return "$ " + CURRENCY.format(value);
    }

    private String encode(String text) {

        return URLEncoder.encode(
                text,
                StandardCharsets.UTF_8
        );
    }

    /**
     * Formulario de crear (videogame null)
     * o editar (valores del videojuego).
     *
     * El código solo aparece al crear,
     * porque no se puede editar.
     */
    private String fields(Videogame videogame) {

        String codeField =
                videogame == null
                        ? field(
                        "Código",
                        "code",
                        "",
                        true
                )
                        : "";

        return codeField

                + field(
                "Título",
                "title",
                videogame == null
                        ? ""
                        : videogame.getTitle(),
                true
        )

                + field(
                "Género",
                "gender",
                videogame == null
                        ? ""
                        : videogame.getGender(),
                true
        )

                + field(
                "Precio",
                "price",
                videogame == null
                        ? ""
                        : String.valueOf(
                        videogame.getPrice()
                ),
                true
        )

                + field(
                "Stock",
                "stock",
                videogame == null
                        ? ""
                        : String.valueOf(
                        videogame.getStock()
                ),
                true
        );
    }

    private String field(
            String label,
            String name,
            String value,
            boolean required) {

        return "<label for=\"" + name + "\">"
                + label
                + "</label>"

                + "<input id=\"" + name + "\""
                + " name=\"" + name + "\""
                + " value=\"" + value + "\""
                + (required ? " required" : "")
                + "/>";
    }

    // ------------------------------------------------------------------
    // Página HTML
    // ------------------------------------------------------------------

    /**
     * Envuelve el contenido en el documento HTML completo.
     */
    private String page(
            String title,
            String body) {

        return """
                <!DOCTYPE html>
                <html lang="es">

                <head>

                    <meta charset="UTF-8"/>

                    <title>%s · Monolito</title>

                    <style>

                        body {
                            font-family: Calibri, Arial, sans-serif;
                            max-width: 640px;
                            margin: 40px auto;
                            font-size: 18px;
                            text-align: center;
                        }

                        h2 {
                            color: #1f4e79;
                            font-size: 28px;
                        }

                        table {
                            border-collapse: collapse;
                            margin: 16px auto;
                        }

                        th, td {
                            border: 1px solid #1f4e79;
                            padding: 10px 14px;
                            text-align: left;
                            font-size: 16px;
                        }

                        th {
                            background: #e6ebf4;
                            color: #1f4e79;
                        }

                        .msg {
                            color: #1f4e79;
                        }

                        .btn {
                            display: inline-block;
                            padding: 8px 18px;
                            border-radius: 4px;
                            text-decoration: none;
                            font-size: 16px;
                        }

                        .btn-primario {
                            background: #1f4e79;
                            color: #fff;
                        }

                        label {
                            display: block;
                            margin-top: 10px;
                            font-weight: bold;
                        }

                        input {
                            padding: 6px;
                            width: 220px;
                            margin-top: 2px;
                        }

                        .form-acciones {
                            margin-top: 16px;
                        }

                    </style>

                </head>

                <body>

                    %s

                </body>

                </html>
                """.formatted(title, body);
    }
}