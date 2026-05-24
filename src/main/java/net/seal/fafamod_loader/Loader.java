package net.seal.fafamod_loader;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public class Loader implements IModFileCandidateLocator {

    private final Path folder;

    public Loader() throws Exception {
        @SuppressWarnings("resource") final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();

        folder = FMLPaths.GAMEDIR.get().resolve(".fafamod");
        if (!Files.isDirectory(folder)) {
            Files.createDirectories(folder);
        }

        JsonObject json;
        {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.github.com/repos/croncler/fafamod/releases/latest"))
                    .header("accept", "application/vnd.github+json")
                    .GET()
                    .build();

            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());

            json = JsonParser.parseString(res.body()).getAsJsonObject();
        }

        Instant newTime = Instant.parse(json.get("updated_at").getAsString());

        long lastEpoch = 0;
        Path lastPath = folder.resolve("last");
        if (Files.exists(lastPath)) {
            byte[] bytes = Files.readAllBytes(lastPath);
            lastEpoch = ByteBuffer.wrap(bytes).getLong();
        }
        Instant oldTime = Instant.ofEpochMilli(lastEpoch);

        if (newTime.isAfter(oldTime)) {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(json.get("assets").getAsJsonArray().get(0).getAsJsonObject().get("browser_download_url").getAsString()))
                    .GET()
                    .build();
            client.send(req, HttpResponse.BodyHandlers.ofFile(folder.resolve("mod.jar"), StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));

            byte[] bytes = ByteBuffer.allocate(Long.BYTES).putLong(newTime.toEpochMilli()).array();
            Files.write(lastPath, bytes);
        }
    }

    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        Path modPath = folder.resolve("mod.jar");
        if (!Files.exists(modPath)) {
            throw new RuntimeException("FAILED TO GET FAFAMOD");
        }

        pipeline.addPath(modPath, ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
    }
}
