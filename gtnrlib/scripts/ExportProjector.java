package com.xyp.gtnrlib.client.render.animation;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;

import com.xyp.gtnrlib.client.render.animation.ProjectorGeometry.Part;
import com.xyp.gtnrlib.client.render.animation.ProjectorGeometry.Point;

/** Rebuild the offline viewer's embedded mesh from the actual in-game triangles. */
public final class ExportProjector {

    public static void main(String[] args) throws IOException {
        var page = Path.of("gtnrlib/docs/wrist-projector.html");
        var html = Files.readString(page);
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            for (Part part : Part.values()) {
                out.writeUTF(part.name());
                ProjectorGeometry.build(part, (color, a, b, c) -> {
                    try {
                        out.writeInt(color);
                        for (Point point : new Point[] { a, b, c }) {
                            out.writeShort((int) Math.round(point.x() * 10000));
                            out.writeShort((int) Math.round(point.y() * 10000));
                            out.writeShort((int) Math.round(point.z() * 10000));
                        }
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
                out.writeInt(0);
            }
        }
        String data = Base64.getEncoder().encodeToString(bytes.toByteArray());
        String updated = html.replaceFirst("const meshData = '[^']*'", "const meshData = '" + data + "'");
        if (!updated.contains(data)) throw new IOException("Missing meshData in " + page);
        if (!html.equals(updated)) Files.writeString(page, updated);
    }
}
