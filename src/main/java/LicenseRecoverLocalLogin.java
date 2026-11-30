import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Local (offline) login gate shown before any GUI window is created.
 * User name and password are compared case-insensitively. Only SHA-256 digests of the
 * lower-cased credentials are kept in the source. Closing/cancelling the dialog or too many
 * failed attempts terminates the process.
 */
final class LicenseRecoverLocalLogin {
    private static final String USER_HASH =
            "8c6976e5b5410415bde908bd4dee15dfb167a9c873fc4bb8a81f6f2ab448a918"; // admin
    private static final String PASS_HASH =
            "113c658ebcd7fd43e76ca003a2fdf97f4d989673b0691e5977599f9a4c8202b7"; // heheda
    private static final int MAX_ATTEMPTS = 5;
    private static volatile boolean passed;

    private LicenseRecoverLocalLogin() { }

    /** Blocks until the user logs in; exits the JVM when login is cancelled or locked out. */
    static synchronized void require() {
        if (passed) return;
        if (GraphicsEnvironment.isHeadless()) return;
        if (SwingUtilities.isEventDispatchThread()) {
            passed = showDialog();
        } else {
            final boolean[] result = new boolean[1];
            try {
                SwingUtilities.invokeAndWait(new Runnable() {
                    public void run() { result[0] = showDialog(); }
                });
            } catch (Exception ex) {
                result[0] = false;
            }
            passed = result[0];
        }
        if (!passed) System.exit(0);
    }

    static boolean verify(String user, String password) {
        if (user == null || password == null) return false;
        boolean u = MessageDigest.isEqual(sha256(user.trim().toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.US_ASCII),
                USER_HASH.getBytes(StandardCharsets.US_ASCII));
        boolean p = MessageDigest.isEqual(sha256(password.toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.US_ASCII),
                PASS_HASH.getBytes(StandardCharsets.US_ASCII));
        return u & p;
    }

    private static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean showDialog() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignore) { }
        final JDialog dialog = new JDialog((Frame) null, "LicenseRecover 登录", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        final JTextField userField = new JTextField(16);
        final JPasswordField passField = new JPasswordField(16);
        final JLabel message = new JLabel(" ");
        message.setForeground(new Color(0xC0392B));
        final boolean[] ok = new boolean[1];
        final int[] attempts = new int[1];

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(16, 20, 8, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0; c.gridy = 0; form.add(new JLabel("用户名："), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; form.add(userField, c);
        c.gridx = 0; c.gridy = 1; c.fill = GridBagConstraints.NONE; form.add(new JLabel("密　码："), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; form.add(passField, c);
        c.gridx = 0; c.gridy = 2; c.gridwidth = 2; form.add(message, c);

        final JButton login = new JButton("登录");
        JButton cancel = new JButton("退出");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 12, 8, 12));
        buttons.add(login);
        buttons.add(cancel);

        java.awt.event.ActionListener doLogin = new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (verify(userField.getText(), new String(passField.getPassword()))) {
                    ok[0] = true;
                    dialog.dispose();
                    return;
                }
                attempts[0]++;
                passField.setText("");
                if (attempts[0] >= MAX_ATTEMPTS) {
                    dialog.dispose();
                    return;
                }
                message.setText("用户名或密码错误（剩余 " + (MAX_ATTEMPTS - attempts[0]) + " 次）");
                passField.requestFocusInWindow();
            }
        };
        login.addActionListener(doLogin);
        passField.addActionListener(doLogin);
        userField.addActionListener(doLogin);
        cancel.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { dialog.dispose(); }
        });
        userField.addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) dialog.dispose();
            }
        });

        dialog.getRootPane().setDefaultButton(login);
        dialog.getContentPane().add(form, BorderLayout.CENTER);
        dialog.getContentPane().add(buttons, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(null);
        dialog.setAlwaysOnTop(true);
        dialog.setVisible(true);
        return ok[0];
    }
}
