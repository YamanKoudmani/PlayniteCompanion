using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;
using System.Windows.Forms;

namespace PlayniteCompanionBridgeInstaller
{
    static class Program
    {
        private const string AppTitle = "Playnite Companion Bridge";
        private const string ResourceName = "payload.zip";
        private static bool silent = false;

        [STAThread]
        static int Main(string[] args)
        {
            bool force = false;
            foreach (string arg in args)
            {
                if (string.Equals(arg, "--force", StringComparison.OrdinalIgnoreCase)) force = true;
                if (string.Equals(arg, "--silent", StringComparison.OrdinalIgnoreCase)) silent = true;
            }

            try
            {
                if (!force && IsBridgeRunning())
                {
                    Notify(
                        "The Playnite Companion Bridge is already installed and running on this PC.\n\nIf you need to reinstall it, close Playnite first and run this setup again.",
                        AppTitle, MessageBoxButtons.OK, MessageBoxIcon.Information);
                    return 0;
                }

                string appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
                string playniteData = Path.Combine(appData, "Playnite");
                if (!Directory.Exists(playniteData))
                {
                    Notify(
                        "Playnite was not found on this PC.\n\nInstall Playnite, open it once, then run this setup again.",
                        AppTitle, MessageBoxButtons.OK, MessageBoxIcon.Warning);
                    return 1;
                }

                StopPlaynite();

                string target = Path.Combine(playniteData, "Extensions", "PlayniteCompanionBridge");
                if (Directory.Exists(target)) Directory.Delete(target, true);
                Directory.CreateDirectory(target);
                ExtractPayload(target);
                RemoveDevelopmentOverride(playniteData, target);
                EnsurePluginButtonAlignmentLeft(playniteData);
                StartPlaynite();

                Notify(
                    "Playnite Companion Bridge is installed.\n\nPlaynite has been restarted. Return to the Playnite Companion app on your phone and tap Find my PC.",
                    AppTitle, MessageBoxButtons.OK, MessageBoxIcon.Information);
                return 0;
            }
            catch (Exception ex)
            {
                Notify(
                    "Install failed:\n" + ex.Message,
                    AppTitle, MessageBoxButtons.OK, MessageBoxIcon.Error);
                return 1;
            }
        }

        private static void Notify(string text, string caption, MessageBoxButtons buttons, MessageBoxIcon icon)
        {
            if (!silent) MessageBox.Show(text, caption, buttons, icon);
        }

        private static bool IsBridgeRunning()
        {
            try
            {
                HttpWebRequest request = (HttpWebRequest)WebRequest.Create("http://127.0.0.1:9999/health");
                request.Timeout = 1500;
                request.ReadWriteTimeout = 1500;
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                {
                    return response.StatusCode == HttpStatusCode.OK;
                }
            }
            catch
            {
                return false;
            }
        }

        private static void StopPlaynite()
        {
            Process[] procs = Process.GetProcessesByName("Playnite.DesktopApp");
            foreach (Process p in procs)
            {
                try { p.CloseMainWindow(); } catch { }
            }
            DateTime deadline = DateTime.UtcNow.AddSeconds(7);
            while (DateTime.UtcNow < deadline)
            {
                bool any = false;
                foreach (Process p in procs)
                {
                    try { if (!p.HasExited) any = true; } catch { }
                }
                if (!any) return;
                Thread.Sleep(250);
            }
            foreach (Process p in procs)
            {
                try { if (!p.HasExited) p.Kill(); } catch { }
            }
            foreach (Process p in procs)
            {
                try { p.WaitForExit(5000); } catch { }
            }
        }

        private static string FindPlayniteExe()
        {
            string local = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            string[] candidates = new string[]
            {
                Path.Combine(local, "Playnite", "Playnite.DesktopApp.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Playnite", "Playnite.DesktopApp.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Playnite", "Playnite.DesktopApp.exe")
            };
            foreach (string candidate in candidates)
            {
                if (File.Exists(candidate)) return candidate;
            }
            return null;
        }

        private static void StartPlaynite()
        {
            string exe = FindPlayniteExe();
            if (exe == null) return;
            try
            {
                ProcessStartInfo info = new ProcessStartInfo();
                info.FileName = exe;
                info.UseShellExecute = true;
                Process.Start(info);
            }
            catch
            {
                // The extension is installed even if Playnite cannot be started automatically.
            }
        }

        private static void ExtractPayload(string targetDir)
        {
            Assembly assembly = Assembly.GetExecutingAssembly();
            using (Stream stream = assembly.GetManifestResourceStream(ResourceName))
            {
                if (stream == null) throw new InvalidOperationException("Installer payload is missing.");
                string fullTarget = Path.GetFullPath(targetDir);
                using (ZipArchive archive = new ZipArchive(stream, ZipArchiveMode.Read))
                {
                    foreach (ZipArchiveEntry entry in archive.Entries)
                    {
                        if (string.IsNullOrEmpty(entry.Name)) continue;
                        string destination = Path.GetFullPath(Path.Combine(fullTarget, entry.FullName.Replace('/', Path.DirectorySeparatorChar)));
                        if (!destination.StartsWith(fullTarget, StringComparison.OrdinalIgnoreCase)) continue;
                        string parent = Path.GetDirectoryName(destination);
                        if (!Directory.Exists(parent)) Directory.CreateDirectory(parent);
                        entry.ExtractToFile(destination, true);
                    }
                }
            }
        }

        private static void EnsurePluginButtonAlignmentLeft(string playniteData)
        {
            string configPath = Path.Combine(playniteData, "config.json");
            if (!File.Exists(configPath)) return;
            try
            {
                string json = File.ReadAllText(configPath);
                string updated = System.Text.RegularExpressions.Regex.Replace(json, "\"PluginTopPanelAlignment\"\\s*:\\s*\\d+", "\"PluginTopPanelAlignment\": 0");
                if (updated != json)
                {
                    File.Copy(configPath, configPath + ".backup-playnite-companion", true);
                    File.WriteAllText(configPath, updated, new UTF8Encoding(false));
                }
            }
            catch
            {
                // Alignment cleanup is best effort.
            }
        }

        private static void RemoveDevelopmentOverride(string playniteData, string installedTarget)
        {
            string configPath = Path.Combine(playniteData, "config.json");
            if (!File.Exists(configPath)) return;
            try
            {
                string json = File.ReadAllText(configPath);
                JavaScriptSerializer serializer = new JavaScriptSerializer();
                serializer.MaxJsonLength = 20 * 1024 * 1024;
                Dictionary<string, object> root = serializer.Deserialize<Dictionary<string, object>>(json);
                object raw;
                if (root == null || !root.TryGetValue("DevelExtenions", out raw)) return;
                object[] entries = raw as object[];
                if (entries == null) return;

                List<object> kept = new List<object>();
                bool changed = false;
                foreach (object entry in entries)
                {
                    Dictionary<string, object> dict = entry as Dictionary<string, object>;
                    string item = dict != null && dict.ContainsKey("Item") ? Convert.ToString(dict["Item"]) : string.Empty;
                    bool isOurDevExtension = item.IndexOf("MiniServer", StringComparison.OrdinalIgnoreCase) >= 0 ||
                        item.IndexOf("PlayniteCompanionBridge", StringComparison.OrdinalIgnoreCase) >= 0;
                    if (isOurDevExtension) changed = true;
                    else kept.Add(entry);
                }
                if (!changed) return;

                File.Copy(configPath, configPath + ".backup-playnite-companion", true);
                root["DevelExtenions"] = kept.ToArray();
                string updated = serializer.Serialize(root);
                File.WriteAllText(configPath, updated, new UTF8Encoding(false));
            }
            catch
            {
                // Config cleanup is best effort; the extension files are already installed.
            }
        }
    }
}
