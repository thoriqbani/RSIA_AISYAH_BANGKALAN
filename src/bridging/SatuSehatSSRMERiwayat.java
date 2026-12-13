package bridging;

import fungsi.koneksiDB;
import fungsi.validasi;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.concurrent.Worker.State;
import static javafx.concurrent.Worker.State.FAILED;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.web.PopupFeatures;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebEvent;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Callback;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Dialog Viewer Embedded JavaFX WebView untuk SATUSEHAT Rekam Medis Elektronik (SSRME).
 * Memanfaatkan JavaFX WebView bawaan modul i-Care BPJS Khanza (JFXPanel, WebView, WebEngine)
 * sehingga DPJP dapat langsung membaca ringkasan rekam medis pasien terintegrasi Kemenkes
 * di dalam aplikasi SIMRS tanpa perlu membuka peramban luar (Chrome/Edge).
 * 
 * @author Tim IT RSIA ESTO EBHU / Khanza
 */
public final class SatuSehatSSRMERiwayat extends JDialog {
    private final validasi Valid = new validasi();
    private final JFXPanel jfxPanel = new JFXPanel();
    private WebEngine engine;
    private final widget.Label lblStatus = new widget.Label();
    private final widget.TextBox txtURL = new widget.TextBox();
    private final JProgressBar progressBar = new JProgressBar();

    private widget.InternalFrame internalFrame1;
    private widget.panelisi panelHeader;
    private widget.panelisi panelFooter;
    private widget.panelisi panelContent;
    private widget.Label lblPasien;
    private widget.TextBox txtPasien;
    private widget.Button btnReload;
    private widget.Button btnBrowserLuar;
    private widget.Button btnSalinLink;
    private widget.Button btnKeluar;
    private String currentUrl = "";

    public SatuSehatSSRMERiwayat(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        setUndecorated(true);
        setResizable(false);
        initComponents();
        this.setLocation(10, 2);
        setSize(960, 680);
    }

    private void initComponents() {
        lblStatus.setText("Siap");
        lblStatus.setFont(new java.awt.Font("Tahoma", 0, 11));
        progressBar.setFont(new java.awt.Font("Tahoma", 0, 11));

        internalFrame1 = new widget.InternalFrame();
        internalFrame1.setBorder(javax.swing.BorderFactory.createTitledBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(240, 245, 235)),
            "::[ SATUSEHAT Rekam Medis Elektronik (SSRME) - Kemenkes RI ]::",
            javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
            javax.swing.border.TitledBorder.DEFAULT_POSITION,
            new java.awt.Font("Tahoma", 0, 11),
            new java.awt.Color(50, 50, 50)
        ));
        internalFrame1.setLayout(new BorderLayout(1, 1));

        // Header Panel
        panelHeader = new widget.panelisi();
        panelHeader.setPreferredSize(new Dimension(100, 44));
        panelHeader.setLayout(new FlowLayout(FlowLayout.LEFT, 5, 8));

        lblPasien = new widget.Label();
        lblPasien.setText("Pasien :");
        lblPasien.setPreferredSize(new Dimension(50, 23));
        panelHeader.add(lblPasien);

        txtPasien = new widget.TextBox();
        txtPasien.setEditable(false);
        txtPasien.setPreferredSize(new Dimension(280, 23));
        panelHeader.add(txtPasien);

        widget.Label lblLink = new widget.Label();
        lblLink.setText("Tautan :");
        lblLink.setPreferredSize(new Dimension(50, 23));
        panelHeader.add(lblLink);

        txtURL.setEditable(false);
        txtURL.setPreferredSize(new Dimension(260, 23));
        txtURL.setBackground(new java.awt.Color(245, 250, 240));
        panelHeader.add(txtURL);

        btnReload = new widget.Button();
        btnReload.setIcon(new ImageIcon(getClass().getResource("/picture/190.png")));
        btnReload.setText("Muat Ulang");
        btnReload.setFont(new java.awt.Font("Tahoma", 0, 11));
        btnReload.setGlassColor(new java.awt.Color(255, 255, 255));
        btnReload.setForeground(new java.awt.Color(50, 50, 50));
        btnReload.setMnemonic('U'); btnReload.setToolTipText("Alt+U (Muat ulang halaman)"); btnReload.setName("btnReload");
        btnReload.setPreferredSize(new Dimension(105, 23));
        btnReload.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!currentUrl.isEmpty()) {
                    loadURL(currentUrl);
                }
            }
        });
        panelHeader.add(btnReload);

        btnBrowserLuar = new widget.Button();
        btnBrowserLuar.setIcon(new ImageIcon(getClass().getResource("/picture/Search-16x16.png")));
        btnBrowserLuar.setMnemonic('P');
        btnBrowserLuar.setText("Peramban Luar");
        btnBrowserLuar.setFont(new java.awt.Font("Tahoma", 0, 11));
        btnBrowserLuar.setToolTipText("Alt+P (Buka tautan di peramban sistem)");
        btnBrowserLuar.setName("btnBrowserLuar");
        btnBrowserLuar.setPreferredSize(new Dimension(125, 23));
        btnBrowserLuar.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                bukaBrowserLuar();
            }
        });
        panelHeader.add(btnBrowserLuar);

        btnKeluar = new widget.Button();
        btnKeluar.setIcon(new ImageIcon(getClass().getResource("/picture/exit.png")));
        btnKeluar.setMnemonic('K');
        btnKeluar.setText("Keluar");
        btnKeluar.setFont(new java.awt.Font("Tahoma", 0, 11));
        btnKeluar.setToolTipText("Alt+K");
        btnKeluar.setName("btnKeluar");
        btnKeluar.setPreferredSize(new Dimension(90, 23));
        btnKeluar.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        panelHeader.add(btnKeluar);

        internalFrame1.add(panelHeader, BorderLayout.NORTH);

        // Content Panel (WebView)
        panelContent = new widget.panelisi();
        panelContent.setLayout(new BorderLayout());
        panelContent.add(jfxPanel, BorderLayout.CENTER);
        internalFrame1.add(panelContent, BorderLayout.CENTER);

        // Footer Panel
        panelFooter = new widget.panelisi();
        panelFooter.setPreferredSize(new Dimension(100, 36));
        panelFooter.setLayout(new FlowLayout(FlowLayout.RIGHT, 6, 6));

        progressBar.setPreferredSize(new Dimension(160, 18));
        progressBar.setStringPainted(true);
        panelFooter.add(progressBar);

        lblStatus.setPreferredSize(new Dimension(220, 20));
        panelFooter.add(lblStatus);

        btnSalinLink = new widget.Button();
        btnSalinLink.setIcon(new ImageIcon(getClass().getResource("/picture/10447_chain_link_web_icon.png")));
        btnSalinLink.setText("Salin Link");
        btnSalinLink.setFont(new java.awt.Font("Tahoma", 0, 11));
        btnSalinLink.setGlassColor(new java.awt.Color(255, 255, 255));
        btnSalinLink.setForeground(new java.awt.Color(50, 50, 50));
        btnSalinLink.setToolTipText("Salin tautan SSRME ke Clipboard");
        btnSalinLink.setPreferredSize(new Dimension(100, 23));
        btnSalinLink.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!currentUrl.isEmpty()) {
                    StringSelection selection = new StringSelection(currentUrl);
                    Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                    clipboard.setContents(selection, selection);
                    JOptionPane.showMessageDialog(rootPane, "Tautan berhasil disalin ke clipboard!");
                }
            }
        });
        panelFooter.add(btnSalinLink);

        btnKeluar = new widget.Button();
        btnKeluar.setIcon(new ImageIcon(getClass().getResource("/picture/exit.png")));
        btnKeluar.setText("Keluar");
        btnKeluar.setFont(new java.awt.Font("Tahoma", 0, 11));
        btnKeluar.setGlassColor(new java.awt.Color(255, 255, 255));
        btnKeluar.setForeground(new java.awt.Color(50, 50, 50));
        btnKeluar.setPreferredSize(new Dimension(85, 23));
        btnKeluar.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                CloseScene();
                dispose();
            }
        });
        panelFooter.add(btnKeluar);

        internalFrame1.add(panelFooter, BorderLayout.SOUTH);

        getContentPane().add(internalFrame1);
        pack();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                CloseScene();
            }
        });
    }

    public void setPasien(String infoPasien, String url) {
        txtPasien.setText(infoPasien != null ? infoPasien : "");
        currentUrl = url != null ? url.trim() : "";
        txtURL.setText(currentUrl);
    }

    static {
        try {
            Platform.setImplicitExit(false);
        } catch (Throwable t) {
        }
    }

    private void createSceneInternal() {
        WebView view = new WebView();
        engine = view.getEngine();
        engine.setJavaScriptEnabled(true);

        engine.setCreatePopupHandler(new Callback<PopupFeatures, WebEngine>() {
            @Override
            public WebEngine call(PopupFeatures p) {
                Stage stage = new Stage(StageStyle.TRANSPARENT);
                return view.getEngine();
            }
        });

        engine.titleProperty().addListener((ObservableValue<? extends String> observable, String oldValue, final String newValue) -> {
            SwingUtilities.invokeLater(() -> {
                if (newValue != null && !newValue.isEmpty()) {
                    SatuSehatSSRMERiwayat.this.setTitle("::[ SSRME Kemenkes - " + newValue + " ]::");
                }
            });
        });

        engine.setOnStatusChanged((final WebEvent<String> event) -> {
            SwingUtilities.invokeLater(() -> {
                lblStatus.setText(event.getData());
            });
        });

        engine.getLoadWorker().workDoneProperty().addListener((ObservableValue<? extends Number> observableValue, Number oldValue, final Number newValue) -> {
            SwingUtilities.invokeLater(() -> {
                progressBar.setValue(newValue.intValue());
            });
        });

        engine.getLoadWorker().exceptionProperty().addListener((ObservableValue<? extends Throwable> o, Throwable old, final Throwable value) -> {
            if (engine.getLoadWorker().getState() == FAILED) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(
                        panelContent,
                        (value != null) ?
                            engine.getLocation() + "\n" + value.getMessage() :
                            engine.getLocation() + "\nGagal memuat halaman SSRME.",
                        "Koneksi SSRME Gagal",
                        JOptionPane.ERROR_MESSAGE);
                });
            }
        });

        engine.locationProperty().addListener((ObservableValue<? extends String> ov, String oldValue, final String newValue) -> {
            SwingUtilities.invokeLater(() -> {
                txtURL.setText(newValue);
            });
        });

        engine.getLoadWorker().stateProperty().addListener(new ChangeListener<State>() {
            @Override
            public void changed(ObservableValue ov, State oldState, State newState) {
                if (newState == State.SUCCEEDED) {
                    try {
                        System.out.println("SSRME Loaded URL: " + engine.getLocation());
                        SwingUtilities.invokeLater(() -> {
                            lblStatus.setText("Selesai dimuat");
                        });
                    } catch (Exception ex) {
                        System.out.println("Notifikasi SSRME WebView: " + ex);
                    }
                }
            }
        });

        jfxPanel.setScene(new Scene(view));
    }

    public void loadURL(String url) {
        currentUrl = url != null ? url.trim() : "";
        txtURL.setText(currentUrl);
        if (currentUrl.isEmpty()) return;

        Platform.runLater(() -> {
            try {
                if (engine == null) {
                    createSceneInternal();
                }
                engine.load(currentUrl);
            } catch (Exception exception) {
                System.out.println("Error loadURL SSRME: " + exception);
            }
        });
    }

    private void bukaBrowserLuar() {
        if (currentUrl == null || currentUrl.isEmpty()) {
            JOptionPane.showMessageDialog(rootPane, "Tautan masih kosong.");
            return;
        }
        try {
            URI uri = new URI(currentUrl);
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
            } else {
                JOptionPane.showMessageDialog(rootPane, "Browser sistem operasi tidak didukung.");
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(rootPane, "Gagal membuka browser luar: " + ex.getMessage());
        }
    }

    public void CloseScene() {
        Platform.setImplicitExit(false);
        if (engine != null) {
            Platform.runLater(() -> {
                try {
                    engine.load("about:blank");
                } catch (Exception ex) {
                }
            });
        }
    }
}
