package khanzahmsservicesatusehat;

import javax.swing.SwingUtilities;

/**
 *
 * @author windiartonugroho
 */
public class KhanzaHMSServiceSatuSehat {

    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            frmUtama frame = new frmUtama();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
    
}
