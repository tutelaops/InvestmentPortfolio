package com.portfolio;

import com.portfolio.ui.PortfolioAppFrame;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PortfolioAppFrame().setVisible(true));
    }
}