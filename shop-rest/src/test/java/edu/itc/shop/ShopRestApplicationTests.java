package edu.itc.shop;

import edu.itc.shop.api.dto.ProductDto;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.xml.bind.JAXBContext;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopRestApplicationTests {

    private HttpServer server;
    private HttpClient client;
    private URI baseUri;

    @BeforeEach
    void startServer() {
        server = GrizzlyHttpServerFactory.createHttpServer(
                URI.create("http://localhost:0/api/"), Main.configure());
        int port = server.getListener("grizzly").getPort();
        baseUri = URI.create("http://localhost:" + port + "/api/products");
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.shutdownNow();
        }
    }

    @Test
    void xmlProductCanBeUnmarshalled() throws Exception {
        String product = """
                <product>
                    <name>Teapot</name>
                    <sku>TP-XML-01</sku>
                    <price>31.00</price>
                    <stock>5</stock>
                </product>
                """;
        ProductDto parsed = (ProductDto) JAXBContext.newInstance(ProductDto.class)
                .createUnmarshaller()
                .unmarshal(new StringReader(product));

        assertEquals("TP-XML-01", parsed.sku);
    }

    @Test
    void catalogListsSeededProducts() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(baseUri).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("TP-01"));
        assertTrue(response.body().contains("MG-02"));
        assertTrue(response.body().contains("TS-03"));
    }

    @Test
    void createsAndReadsProductAsXml() throws Exception {
        String product = """
                <product>
                    <name>Teapot</name>
                    <sku>TP-XML-01</sku>
                    <price>31.00</price>
                    <stock>5</stock>
                </product>
                """;

        HttpResponse<String> created = client.send(
                HttpRequest.newBuilder(baseUri)
                        .header("Content-Type", "application/xml")
                        .header("Accept", "application/xml")
                        .POST(HttpRequest.BodyPublishers.ofString(product))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(201, created.statusCode(), created.body());

        HttpResponse<String> fetched = client.send(
                HttpRequest.newBuilder(URI.create(baseUri + "/TP-XML-01"))
                        .header("Accept", "application/xml")
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, fetched.statusCode());
        assertTrue(fetched.body().contains("<name>Teapot</name>"));
        assertTrue(fetched.body().contains("<sku>TP-XML-01</sku>"));
        assertTrue(fetched.body().contains("<price>31.00</price>"));
    }
}
