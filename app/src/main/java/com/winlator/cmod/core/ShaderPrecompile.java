package com.winlator.cmod.core;

import android.util.Log;

import com.winlator.cmod.container.Container;
import com.winlator.cmod.container.Shortcut;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

/**
 * WinSys shader precompile.
 *
 * Every game gets its own shader cache inside each container it runs in, on the
 * container's C: drive (C:\winsys-shaders\&lt;game&gt;\), holding DXVK's pipeline state
 * cache, vkd3d-proton's cache and Mesa's disk cache. DXVK and vkd3d-proton are Windows
 * DLLs, so they get the Windows path; Mesa runs on the Linux side and gets the real path.
 *
 * Shaders only exist once a game has created them, so the first launch records them.
 * On every later launch the recorded pipelines are compiled up front, on every CPU core,
 * while the game is still loading: DXVK reads the state cache and builds each pipeline
 * the moment the game hands over its shaders, instead of mid-gameplay. The loading
 * screen shows how many cached shaders are being precompiled.
 */
public final class ShaderPrecompile {

    private static final String TAG = "WinSysShaders";
    private static final String CACHE_ROOT = ".wine/drive_c/winsys-shaders";
    private static final String CACHE_ROOT_WINDOWS = "C:\\winsys-shaders\\";

    public static final class Result {
        public final File dir;
        public final int cachedPipelines;
        public final long cacheBytes;

        Result(File dir, int cachedPipelines, long cacheBytes) {
            this.dir = dir;
            this.cachedPipelines = cachedPipelines;
            this.cacheBytes = cacheBytes;
        }

        public boolean hasCache() {
            return cachedPipelines > 0 || cacheBytes > 0;
        }
    }

    private ShaderPrecompile() {}

    /**
     * Points every shader cache at this game's folder and, when the game has a cache from
     * earlier sessions, sets DXVK up to compile all of it while the game loads.
     * Never throws: a problem here must not stop the game from starting.
     */
    public static Result prepare(Container container, Shortcut shortcut, EnvVars envVars, String dxwrapper, String dxvkVersion) {
        try {
            String key = gameKey(shortcut);
            File dir = new File(new File(container.getRootDir(), CACHE_ROOT), key);
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Can't create " + dir);
            String windowsDir = CACHE_ROOT_WINDOWS + key;

            envVars.put("DXVK_STATE_CACHE_PATH", windowsDir);
            envVars.put("VKD3D_SHADER_CACHE_PATH", windowsDir);
            if (!"true".equalsIgnoreCase(envVars.get("MESA_SHADER_CACHE_DISABLE"))) {
                File mesa = new File(dir, "mesa");
                //noinspection ResultOfMethodCallIgnored
                mesa.mkdirs();
                envVars.put("MESA_SHADER_CACHE_DIR", mesa.getAbsolutePath());
            }

            int pipelines = 0;
            long bytes = 0;
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (!f.isFile()) continue;
                    String name = f.getName().toLowerCase(Locale.ROOT);
                    if (name.endsWith(".dxvk-cache")) {
                        pipelines += countDxvkEntries(f);
                        bytes += f.length();
                    } else if (name.startsWith("vkd3d-proton")) {
                        bytes += f.length();
                    }
                }
            }

            boolean dxvk = dxwrapper != null && dxwrapper.contains("dxvk");
            if (dxvk && pipelines > 0) {
                // Compile the cached pipelines on every core while the game loads.
                writeDxvkConfig(dir, windowsDir, envVars, Runtime.getRuntime().availableProcessors());
            }
            if (dxvk && dxvkVersion != null && dxvkVersion.startsWith("2")) {
                Log.i(TAG, "DXVK " + dxvkVersion + " has no state cache; only vkd3d/Mesa caches are kept for this game");
            }
            Log.i(TAG, "Shader cache " + dir + ": " + pipelines + " cached pipelines, " + bytes + " bytes");
            return new Result(dir, pipelines, bytes);
        } catch (Throwable t) {
            Log.w(TAG, "Shader cache setup skipped", t);
            return new Result(null, 0, 0);
        }
    }

    /** One folder per game: the exe name plus a hash of its full Windows path, e.g. "tru.exe-1a2b3c4d". */
    static String gameKey(Shortcut shortcut) {
        if (shortcut == null) return "desktop";
        String path = shortcut.path != null && !shortcut.path.isEmpty() ? shortcut.path : shortcut.name;
        String exe = path.substring(Math.max(path.lastIndexOf('\\'), path.lastIndexOf('/')) + 1);
        String safe = exe.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        if (safe.isEmpty()) safe = "game";
        if (safe.length() > 48) safe = safe.substring(0, 48);
        return safe + "-" + String.format(Locale.ROOT, "%08x", path.toLowerCase(Locale.ROOT).hashCode());
    }

    /**
     * Counts pipelines in a DXVK 1.x state cache: a "DXVK" header (magic, version, entry size)
     * followed by entries that each start with a 32-bit header (8-bit stage mask, 24-bit size).
     * Returns 0 for anything it doesn't recognise.
     */
    static int countDxvkEntries(File file) {
        try (InputStream in = new FileInputStream(file)) {
            byte[] data = readAll(in, 64L << 20);
            return countDxvkEntries(data);
        } catch (IOException e) {
            return 0;
        }
    }

    static int countDxvkEntries(byte[] data) {
        if (data.length < 12 || data[0] != 'D' || data[1] != 'X' || data[2] != 'V' || data[3] != 'K') return 0;
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int version = b.getInt(4);
        int fixedSize = b.getInt(8);
        int pos = 12;
        int count = 0;
        if (version < 8) {
            // Old fixed-size format.
            if (fixedSize <= 0) return 0;
            return (data.length - pos) / fixedSize;
        }
        while (pos + 4 <= data.length) {
            int header = b.getInt(pos);
            int size = header >>> 8;
            if (size <= 0 || pos + 4 + size > data.length) break;
            pos += 4 + size;
            count++;
        }
        return count;
    }

    /** Adds dxvk.numCompilerThreads to a per-game dxvk.conf, keeping any config the container already uses. */
    private static void writeDxvkConfig(File dir, String windowsDir, EnvVars envVars, int threads) throws IOException {
        StringBuilder conf = new StringBuilder();
        String existing = envVars.get("DXVK_CONFIG_FILE");
        if (existing != null && existing.startsWith("/")) {
            File f = new File(existing);
            if (f.isFile()) {
                conf.append(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)).append('\n');
            }
        }
        conf.append("# WinSys shader precompile: build cached pipelines on all cores while loading\n");
        conf.append("dxvk.numCompilerThreads = ").append(Math.max(1, threads)).append('\n');
        File out = new File(dir, "winsys-dxvk.conf");
        try (OutputStream os = new FileOutputStream(out)) {
            os.write(conf.toString().getBytes(StandardCharsets.UTF_8));
        }
        envVars.put("DXVK_CONFIG_FILE", windowsDir + "\\winsys-dxvk.conf");
    }

    private static byte[] readAll(InputStream in, long limit) throws IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[64 * 1024];
        int n;
        long total = 0;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > limit) break;
            o.write(buf, 0, n);
        }
        return o.toByteArray();
    }
}
