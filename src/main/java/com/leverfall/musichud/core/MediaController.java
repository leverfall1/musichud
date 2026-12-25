package com.leverfall.musichud.core;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Background OS media session reader & controller (Windows SMTC, Linux MPRIS/playerctl, macOS osascript).
 * Never blocks the Minecraft render or game tick thread.
 * Author: by leverfall_
 */
public final class MediaController {
    private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    private static final boolean IS_WINDOWS = OS.contains("win");
    private static final boolean IS_MAC = OS.contains("mac");

    private static final AtomicReference<MediaInfo> CURRENT = new AtomicReference<>(MediaInfo.EMPTY);
    private static final ScheduledExecutorService POLLER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MusicHUD-MediaPoller");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService ACTIONS = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MusicHUD-MediaActions");
        t.setDaemon(true);
        return t;
    });

    private static volatile boolean started = false;

    private static final String WIN_GET_INFO_PS = String.join("\n",
            "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
            "try {",
            "  Add-Type -AssemblyName System.Runtime.WindowsRuntime | Out-Null",
            "  $asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
            "  Function Await($WinRtTask, $ResultType) {",
            "    $asTask = $asTaskGeneric.MakeGenericMethod($ResultType)",
            "    $netTask = $asTask.Invoke($null, @($WinRtTask))",
            "    $netTask.Wait(1500) | Out-Null",
            "    return $netTask.Result",
            "  }",
            "  $mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]",
            "  $mgr = Await ($mgrType::RequestAsync()) $mgrType",
            "  $session = $mgr.GetCurrentSession()",
            "  if ($null -eq $session) { Write-Output 'NONE'; exit 0 }",
            "  $pb = $session.GetPlaybackInfo()",
            "  $status = if ($pb.PlaybackStatus -eq 'Playing') { 'Playing' } else { 'Paused' }",
            "  $propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]",
            "  $props = Await ($session.TryGetMediaPropertiesAsync()) $propsType",
            "  $title = ($props.Title -replace '[\r\n]', ' ').Trim()",
            "  $artist = ($props.Artist -replace '[\r\n]', ' ').Trim()",
            "  Write-Output "$status|||$artist|||$title"",
            "} catch {",
            "  Write-Output 'NONE'",
            "}"
    );

    private MediaController() {}

    public static void start() {
        if (started) return;
        started = true;
        POLLER.scheduleWithFixedDelay(MediaController::pollSafe, 0, 1250, TimeUnit.MILLISECONDS);
    }

    public static MediaInfo getCurrent() {
        return CURRENT.get();
    }

    public static void togglePlayPause() {
        ACTIONS.submit(() -> runControl("playpause"));
    }

    public static void previousTrack() {
        ACTIONS.submit(() -> runControl("previous"));
    }

    public static void nextTrack() {
        ACTIONS.submit(() -> runControl("next"));
    }

    private static void pollSafe() {
        try {
            MediaInfo info;
            if (IS_WINDOWS) {
                info = pollWindows();
            } else if (IS_MAC) {
                info = pollMac();
            } else {
                info = pollLinux();
            }
            CURRENT.set(info);
        } catch (Throwable ignored) {
            CURRENT.set(MediaInfo.EMPTY);
        }
    }

    private static MediaInfo pollWindows() {
        String out = execWindowsPs(WIN_GET_INFO_PS, 3);
        return parseLine(out);
    }

    private static MediaInfo pollLinux() {
        String out = exec(new String[]{"playerctl", "metadata", "--format", "{{status}}|||{{artist}}|||{{title}}"}, 2);
        return parseLine(out);
    }

    private static MediaInfo pollMac() {
        String script =
                "if application \"Spotify\" is running then\n" +
                "  tell application \"Spotify\"\n" +
                "    set s to player state as string\n" +
                "    if s is \"playing\" or s is \"paused\" then\n" +
                "      return (s & \"|||\" & artist of current track & \"|||\" & name of current track)\n" +
                "    end if\n" +
                "  end tell\n" +
                "end if\n" +
                "if application \"Music\" is running then\n" +
                "  tell application \"Music\"\n" +
                "    set s to player state as string\n" +
                "    if s is \"playing\" or s is \"paused\" then\n" +
                "      return (s & \"|||\" & artist of current track & \"|||\" & name of current track)\n" +
                "    end if\n" +
                "  end tell\n" +
                "end if\n" +
                "return \"NONE\"";
        String out = exec(new String[]{"osascript", "-e", script}, 2);
        return parseLine(out);
    }

    private static MediaInfo parseLine(String raw) {
        if (raw == null || raw.isBlank() || raw.trim().equalsIgnoreCase("NONE")) {
            return MediaInfo.EMPTY;
        }
        String[] parts = raw.trim().split("\\|\\|\\|", -1);
        if (parts.length < 3) {
            return MediaInfo.EMPTY;
        }
        boolean playing = parts[0].trim().equalsIgnoreCase("playing");
        String artist = parts[1].trim();
        String title = parts[2].trim();
        if (title.isBlank()) {
            return MediaInfo.EMPTY;
        }
        return new MediaInfo(title, artist, playing, true);
    }

    private static void runControl(String action) {
        try {
            if (IS_WINDOWS) {
                String method = switch (action) {
                    case "playpause" -> "TryTogglePlayPauseAsync()";
                    case "previous" -> "TrySkipPreviousAsync()";
                    case "next" -> "TrySkipNextAsync()";
                    default -> null;
                };
                if (method == null) return;
                String ps = String.join("\n",
                        "try {",
                        "  Add-Type -AssemblyName System.Runtime.WindowsRuntime | Out-Null",
                        "  $asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
                        "  Function Await($WinRtTask, $ResultType) {",
                        "    $asTask = $asTaskGeneric.MakeGenericMethod($ResultType)",
                        "    $netTask = $asTask.Invoke($null, @($WinRtTask))",
                        "    $netTask.Wait(1500) | Out-Null",
                        "    return $netTask.Result",
                        "  }",
                        "  $mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]",
                        "  $mgr = Await ($mgrType::RequestAsync()) $mgrType",
                        "  $session = $mgr.GetCurrentSession()",
                        "  if ($null -ne $session) { [void](Await ($session." + method + ") ([bool])) }",
                        "} catch {}"
                );
                execWindowsPs(ps, 3);
            } else if (IS_MAC) {
                String cmd = switch (action) {
                    case "playpause" -> "playpause";
                    case "previous" -> "previous track";
                    case "next" -> "next track";
                    default -> null;
                };
                if (cmd == null) return;
                String script =
                        "if application \"Spotify\" is running then\n" +
                        "  tell application \"Spotify\" to " + cmd + "\n" +
                        "else if application \"Music\" is running then\n" +
                        "  tell application \"Music\" to " + cmd + "\n" +
                        "end if";
                exec(new String[]{"osascript", "-e", script}, 2);
            } else {
                String pArg = switch (action) {
                    case "playpause" -> "play-pause";
                    case "previous" -> "previous";
                    case "next" -> "next";
                    default -> null;
                };
                if (pArg == null) return;
                exec(new String[]{"playerctl", pArg}, 2);
            }
            // Refresh track state immediately after command
            POLLER.schedule(MediaController::pollSafe, 250, TimeUnit.MILLISECONDS);
        } catch (Throwable ignored) {
        }
    }

    private static String execWindowsPs(String script, int timeoutSeconds) {
        String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        return exec(new String[]{
                "powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                "-EncodedCommand", encoded
        }, timeoutSeconds);
    }

    private static String exec(String[] cmd, int timeoutSeconds) {
        Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            process = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (!line.isBlank()) {
                        sb.append(line).append('\n');
                    }
                }
            }
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "";
            }
            return sb.toString();
        } catch (Exception e) {
            if (process != null) process.destroyForcibly();
            return "";
        }
    }
}
