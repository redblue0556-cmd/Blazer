using System;
using System.Drawing;
using System.IO;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace BlockBlazer.Win;

public sealed class MainForm : Form
{
    private readonly WebView2 _webView;
    private bool _isFullscreen;
    private FormWindowState _prevWindowState = FormWindowState.Normal;
    private Rectangle _prevBounds;

    public MainForm()
    {
        Text = "Block Blazer 2D";
        BackColor = Color.FromArgb(20, 33, 95);
        MinimumSize = new Size(400, 680);
        Size = new Size(520, 900);
        StartPosition = FormStartPosition.CenterScreen;
        KeyPreview = true;

        var iconPath = Path.Combine(AppContext.BaseDirectory, "app.ico");
        if (File.Exists(iconPath))
        {
            Icon = new Icon(iconPath);
        }

        _webView = new WebView2
        {
            Dock = DockStyle.Fill,
            DefaultBackgroundColor = Color.FromArgb(20, 33, 95)
        };
        Controls.Add(_webView);

        Load += async (_, _) => await InitializeWebViewAsync();
        KeyDown += (_, e) =>
        {
            if (e.KeyCode == Keys.F11)
            {
                ToggleFullscreen();
                e.Handled = true;
            }
        };
    }

    private async Task InitializeWebViewAsync()
    {
        try
        {
            var userDataFolder = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "BlockBlazer",
                "WebView2"
            );
            var env = await CoreWebView2Environment.CreateAsync(null, userDataFolder);
            await _webView.EnsureCoreWebView2Async(env);

            var settings = _webView.CoreWebView2.Settings;
            settings.AreDefaultContextMenusEnabled = false;
            settings.IsZoomControlEnabled = false;
            settings.IsSwipeNavigationEnabled = false;
            settings.IsStatusBarEnabled = false;
            settings.AreDevToolsEnabled = false;

            var webRoot = Path.Combine(AppContext.BaseDirectory, "web");
            if (Directory.Exists(webRoot))
            {
                _webView.CoreWebView2.SetVirtualHostNameToFolderMapping(
                    "blockblazer.local",
                    webRoot,
                    CoreWebView2HostResourceAccessKind.Allow
                );
                _webView.CoreWebView2.Navigate("https://blockblazer.local/index.html");
            }
            else
            {
                MessageBox.Show(
                    "Folder aset web tidak ditemukan di direktori aplikasi.",
                    "Block Blazer 2D",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error
                );
            }
        }
        catch (Exception ex)
        {
            MessageBox.Show(
                $"Gagal memuat WebView2 Runtime.\nPastikan Microsoft Edge WebView2 terpasang.\n\nDetail: {ex.Message}",
                "Block Blazer 2D",
                MessageBoxButtons.OK,
                MessageBoxIcon.Error
            );
        }
    }

    private void ToggleFullscreen()
    {
        if (!_isFullscreen)
        {
            _prevWindowState = WindowState;
            _prevBounds = Bounds;
            FormBorderStyle = FormBorderStyle.None;
            WindowState = FormWindowState.Maximized;
            _isFullscreen = true;
        }
        else
        {
            FormBorderStyle = FormBorderStyle.Sizable;
            WindowState = _prevWindowState;
            if (_prevWindowState == FormWindowState.Normal)
            {
                Bounds = _prevBounds;
            }
            _isFullscreen = false;
        }
    }
}
