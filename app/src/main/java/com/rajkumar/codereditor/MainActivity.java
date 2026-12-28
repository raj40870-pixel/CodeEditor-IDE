package com.rajkumar.codereditor;

import android.Manifest;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.rajkumar.codereditor.ai.AiAgentController;
import com.rajkumar.codereditor.browser.ProBrowserController;
import com.rajkumar.codereditor.data.Project;
import com.rajkumar.codereditor.databinding.ActivityMainBinding;
import com.rajkumar.codereditor.git.GitHubController;
import com.rajkumar.codereditor.runner.LanguageRunner;
import com.rajkumar.codereditor.runner.RunManager;
import com.rajkumar.codereditor.runner.TemplateManager;
import com.rajkumar.codereditor.server.DevServerForegroundService;
import com.rajkumar.codereditor.terminal.LocalTerminalSession;
import com.rajkumar.codereditor.terminal.TermuxEnvironment;
import com.rajkumar.codereditor.ui.CodeAutoCompleteManager;
import com.rajkumar.codereditor.ui.EditorTabsAdapter;
import com.rajkumar.codereditor.ui.ExplorerTreeAdapter;
import com.rajkumar.codereditor.ui.FSNode;
import com.rajkumar.codereditor.ui.LanguageBadgeHelper;
import com.rajkumar.codereditor.ui.ProGuidesDialogHelper;
import com.rajkumar.codereditor.ui.SyntaxHighlighter;
import com.rajkumar.codereditor.viewmodel.ProjectViewModel;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private DrawerLayout drawerLayout;
    private ProjectViewModel projectViewModel;
    private ExplorerTreeAdapter explorerAdapter;
    private EditorTabsAdapter editorTabsAdapter;

    private Project currentProject;
    private File currentFile;
    private FSNode currentFSNode;
    private boolean isUpdatingText = false;
    private boolean isProjectInitialLoadDone = false;

    private LocalTerminalSession terminalSession;
    private TermuxEnvironment termuxEnv;
    private RunManager runManager;
    private CodeAutoCompleteManager autoCompleteManager;
    private ProBrowserController proBrowserController;
    private AiAgentController aiAgentController;
    private GitHubController gitHubController;
    private SharedPreferences prefs;

    private ActivityResultLauncher<Intent> folderPickerLauncher;
    private ActivityResultLauncher<Intent> filePickerLauncher;
    private ActivityResultLauncher<Intent> voiceInputLauncher;
    private ActivityResultLauncher<Intent> attachmentPickerLauncher;

    public enum MainTab {
        BROWSER, EDITOR, AI, TERMINAL, GIT, EXPLORER
    }
    private MainTab currentMainTab = MainTab.EDITOR;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Ensure status bar icons and nav bar buttons are clearly visible (light icons on dark background)
        WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (insetsController != null) {
            insetsController.setAppearanceLightStatusBars(false);
            insetsController.setAppearanceLightNavigationBars(false);
        }

        // WindowInsets handling for edge-to-edge layout across Android 15/16 (targetSdk 37)
        ViewCompat.setOnApplyWindowInsetsListener(binding.drawerLayout, (v, windowInsets) -> {
            Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets navBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());

            // 1. Top status bar insets (apply to main container + drawer header)
            int topInset = statusBars.top;
            binding.explorerHeader.setPadding(
                    binding.explorerHeader.getPaddingLeft(),
                    topInset,
                    binding.explorerHeader.getPaddingRight(),
                    0
            );

            // 2. Bottom navigation bar and IME (soft keyboard) insets
            int bottomInset = ime.bottom > 0 ? ime.bottom : navBars.bottom;
            binding.mainContentContainer.setBackgroundColor(android.graphics.Color.parseColor("#212121"));
            binding.mainContentContainer.setPadding(
                    0,
                    topInset,
                    0,
                    bottomInset
            );

            binding.leftNavRail.setPadding(
                    0,
                    topInset,
                    0,
                    bottomInset
            );

            binding.navViewContainer.setPadding(
                    0,
                    0,
                    0,
                    navBars.bottom
            );

            return windowInsets;
        });

        drawerLayout = binding.drawerLayout;
        prefs = getSharedPreferences("code_editor_prefs", MODE_PRIVATE);
        projectViewModel = new ViewModelProvider(this).get(ProjectViewModel.class);
        termuxEnv = new TermuxEnvironment(this);
        runManager = new RunManager();

        initActivityLaunchers();

        setupTerminal();
        setupEditor();
        setupEditorTabs();
        setupDrawerAndExplorers();
        setupToolbarActions();
        setupTwoTierBottomBar();
        setupProBottomNavigation();
        proBrowserController = new ProBrowserController(this, binding.tabBrowser);
        proBrowserController.init();
        aiAgentController = new AiAgentController(this, binding.tabAi, termuxEnv, new AiAgentController.Callbacks() {
            @Override
            public String getWorkspaceDir() {
                if (currentProject != null && currentProject.path != null && new File(currentProject.path).exists()) {
                    return currentProject.path;
                }
                return termuxEnv.getProjectsPath();
            }

            @Override
            public void refreshExplorer() {
                if (explorerAdapter != null) {
                    explorerAdapter.rebuildTree();
                }
            }

            @Override
            public void openFileInEditor(File file) {
                if (file != null && file.exists()) {
                    loadFile(file);
                }
            }

            @Override
            public void openUrlInBrowser(String url) {
                if (proBrowserController != null) {
                    proBrowserController.loadUrl(url);
                }
                switchMainTab(MainTab.BROWSER);
            }

            @Override
            public void openNavigationDrawer() {
                if (drawerLayout != null) {
                    drawerLayout.openDrawer(GravityCompat.START);
                }
            }

            @Override
            public void startVoiceInput() {
                Intent intent = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toString());
                intent.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak your coding prompt...");
                try {
                    voiceInputLauncher.launch(intent);
                } catch (android.content.ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "Speech recognition not available on this device.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void startFileAttachmentPicker() {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                        "image/*",
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "text/*"
                });
                try {
                    attachmentPickerLauncher.launch(intent);
                } catch (android.content.ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No file picker found on this device.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public com.rajkumar.codereditor.terminal.TerminalView getTerminalView() {
                return binding != null ? binding.terminalView : null;
            }
        });
        aiAgentController.init();
        gitHubController = new GitHubController(this, binding.tabGit, termuxEnv, new GitHubController.Callbacks() {
            @Override
            public String getActiveWorkingDir() {
                if (currentProject != null && currentProject.path != null && new File(currentProject.path).exists()) {
                    return currentProject.path;
                }
                return termuxEnv.getProjectsPath();
            }

            @Override
            public void openUrlInBrowser(String url) {
                if (proBrowserController != null) {
                    proBrowserController.loadUrl(url);
                }
                switchMainTab(MainTab.BROWSER);
            }

            @Override
            public void onProjectFilesChanged() {
                if (explorerAdapter != null) {
                    explorerAdapter.rebuildTree();
                }
            }

            @Override
            public void onProjectCloned(File clonedDir) {
                currentProject = new Project(clonedDir.getName(), "Auto", clonedDir.getAbsolutePath());
                binding.tvProjectSubtitle.setText(clonedDir.getName().toUpperCase());
                if (explorerAdapter != null) {
                    explorerAdapter.clearExternalFolders();
                    explorerAdapter.setRootDirectory(clonedDir);
                }
                if (editorTabsAdapter != null) {
                    editorTabsAdapter.clearTabs();
                }
                switchMainTab(MainTab.EXPLORER);
            }

            @Override
            public void openToolchainInstaller(String pkgOrTarget, Runnable onComplete) {
                showToolchainInstallDialog(pkgOrTarget, onComplete);
            }

            @Override
            public void appendTerminalOutput(String ansiText) {
                if (binding != null) {
                    binding.terminalView.appendOutput(ansiText);
                }
            }
        });
        gitHubController.init();
        switchMainTab(MainTab.EDITOR);
        com.rajkumar.codereditor.util.AppSecurity.checkTamperAndEnforce(this);
        checkStoragePermissions();
        com.rajkumar.codereditor.util.BinaryCacheManager.cleanupExpiredBinaries(this);
        // Auto-update disabled for standalone store build
        // com.rajkumar.codereditor.util.AppUpdateManager.checkForUpdates(this, false);
    }

    private void checkStoragePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1002);
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        1001
                );
            }
        }
    }

    private void setupTerminal() {
        termuxEnv.clearAptLocks();
        terminalSession = new LocalTerminalSession(
                termuxEnv.getDefaultShell(),
                termuxEnv.getHomePath(),
                termuxEnv.getEnvironment()
        );
        binding.terminalView.attachSession(terminalSession);

        if (com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.isInstalled(this)) {
            binding.terminalView.appendOutput("\u001B[32m[Linux Environment Ready - bash 5.2]\u001B[0m\n");
            binding.terminalView.appendOutput("\u001B[36mTry: 'pkg install clang' or 'pkg install python'\u001B[0m\n");
        } else {
            binding.terminalView.appendOutput("\u001B[32m[Terminal Ready - Base Shell]\u001B[0m\n");
            binding.terminalView.appendOutput("\u001B[33m⚡ Type 'pkg setup' or tap Menu > 'Install Linux Environment' to enable Clang, Python, and pkg package manager.\u001B[0m\n");
        }

        binding.btnTermClear.setOnClickListener(v -> {
            termuxEnv.clearAptLocks();
            if (terminalSession != null) terminalSession.stop();
            DevServerForegroundService.stopBackend(this);
            binding.terminalView.clear();
        });
        binding.ivTerminalToggle.setOnClickListener(v -> switchMainTab(MainTab.EDITOR));
        binding.btnTerminalMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        // Terminal input handling
        binding.btnTerminalSend.setOnClickListener(v -> sendTerminalInput());
        binding.etTerminalInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                sendTerminalInput();
                return true;
            }
            return false;
        });
    }

    private void sendTerminalInput() {
        String input = binding.etTerminalInput.getText().toString().trim();
        if (!input.isEmpty()) {
            if (terminalSession != null && terminalSession.isBusy()) {
                // Program is currently running and waiting for input (e.g. cin >> a in C++)
                binding.terminalView.appendOutput("\u001B[32m" + input + "\u001B[0m\n");
                terminalSession.write(input + "\n");
            } else {
                if (input.equalsIgnoreCase("pkg setup") || input.equalsIgnoreCase("setup-termux") || input.equalsIgnoreCase("install-linux")) {
                    showBootstrapInstallDialog();
                } else if (input.startsWith("pkg install") || input.startsWith("apt install") || input.startsWith("pkg i ")) {
                    String[] parts = input.split("\\s+");
                    String targetPkg = null;
                    for (int i = 2; i < parts.length; i++) {
                        if (!parts[i].startsWith("-")) {
                            targetPkg = parts[i];
                            break;
                        }
                    }
                    if (targetPkg != null && !targetPkg.isEmpty()) {
                        binding.terminalView.appendOutput("\u001B[32m$ " + input + "\u001B[0m\n");
                        showToolchainInstallDialog(targetPkg, null);
                    } else {
                        binding.terminalView.appendOutput("\u001B[33mUsage: pkg install <package_name>\u001B[0m\n");
                    }
                } else if (input.equalsIgnoreCase("clear")) {
                    binding.terminalView.clear();
                } else {
                    if (input.startsWith("pkg ") || input.startsWith("apt ") || input.startsWith("apt-get ") || input.startsWith("dpkg ")) {
                        termuxEnv.clearAptLocks();
                    }
                    binding.terminalView.appendOutput("\u001B[32m$ " + input + "\u001B[0m\n");
                    runTerminalCommand(input, null);
                }
            }
            binding.etTerminalInput.setText("");
        }
    }

    private void runTerminalCommand(String command, String workingDir) {
        if (command != null && (command.contains("pkg ") || command.contains("apt ") || command.contains("dpkg "))) {
            termuxEnv.clearAptLocks();
        }
        if (terminalSession != null) {
            String finalCmd = command;
            if (termuxEnv != null && termuxEnv.isProotAvailable() && command != null && !command.startsWith("pkill")) {
                finalCmd = termuxEnv.wrapWithProot(command, workingDir);
            }
            terminalSession.execute(finalCmd, workingDir, null);
        }
    }

    private void setupToolbarActions() {
        binding.ivMenuToggle.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        // PASTE button: reads clipboard and pastes into editor
        binding.btnToolbarPaste.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
                CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                if (text != null && text.length() > 0) {
                    binding.codeEditor.pasteText(text.toString());
                    Toast.makeText(this, "Pasted from clipboard", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
            }
        });

        // RUN button: compiles and runs active file
        binding.btnToolbarRun.setOnClickListener(v -> runCode());

        // TERMINAL button: directly opens or closes terminal anytime
        binding.btnToggleTerminal.setOnClickListener(v -> toggleTerminalVisibility());

        // SAVE button: saves current file
        binding.btnSave.setOnClickListener(v -> {
            saveCurrentFile();
            String name = currentFSNode != null ? currentFSNode.getName() : (currentFile != null ? currentFile.getName() : "file");
            Toast.makeText(this, "Saved: " + name, Toast.LENGTH_SHORT).show();
        });

        // SEARCH button: toggles in-file find bar
        binding.btnToolbarSearch.setOnClickListener(v -> {
            boolean show = binding.layoutFindBar.getVisibility() != View.VISIBLE;
            binding.layoutFindBar.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) binding.etFindQuery.requestFocus();
        });
        binding.btnFindClose.setOnClickListener(v -> binding.layoutFindBar.setVisibility(View.GONE));
        binding.btnFindNext.setOnClickListener(v -> findInEditor(binding.etFindQuery.getText().toString(), true));
        binding.btnFindPrev.setOnClickListener(v -> findInEditor(binding.etFindQuery.getText().toString(), false));
        binding.etFindQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int count, int after) {
                findInEditor(s.toString(), true);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void toggleTerminalVisibility() {
        if (currentMainTab == MainTab.TERMINAL) {
            switchMainTab(MainTab.EDITOR);
        } else {
            switchMainTab(MainTab.TERMINAL);
            binding.terminalView.post(() -> binding.terminalView.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void setupProBottomNavigation() {
        binding.navEditor.setOnClickListener(v -> switchMainTab(MainTab.EDITOR));
        binding.navAi.setOnClickListener(v -> switchMainTab(MainTab.AI));
        binding.navTerminal.setOnClickListener(v -> switchMainTab(MainTab.TERMINAL));
        binding.navSettings.setOnClickListener(v -> showEditorSettingsDialog());

        // Git shifted inside Drawer Header
        binding.btnExplorerGit.setOnClickListener(v -> toggleDrawerGitPanel());

        // Bottom Monochrome Action Toolbar (Outdent/Indent + Left/Right + Undo/Redo + AI + Symbols + Scroll)
        binding.actOutdent.setOnClickListener(v -> binding.codeEditor.outdentCurrentLine());
        binding.actIndent.setOnClickListener(v -> binding.codeEditor.insertKeyword("    "));
        binding.actUp.setOnClickListener(v -> binding.codeEditor.scrollBy(0, -140));
        binding.actDown.setOnClickListener(v -> binding.codeEditor.scrollBy(0, 140));
        binding.actLeft.setOnClickListener(v -> {
            int sel = binding.codeEditor.getSelectionStart();
            if (sel > 0) binding.codeEditor.setSelection(sel - 1);
            binding.codeEditor.requestFocus();
        });
        binding.actRight.setOnClickListener(v -> {
            int sel = binding.codeEditor.getSelectionStart();
            int len = binding.codeEditor.getText() != null ? binding.codeEditor.getText().length() : 0;
            if (sel < len) binding.codeEditor.setSelection(sel + 1);
            binding.codeEditor.requestFocus();
        });
        binding.actUndo.setOnClickListener(v -> binding.codeEditor.undo());
        binding.actRedo.setOnClickListener(v -> binding.codeEditor.redo());
        binding.actAi.setOnClickListener(v -> switchMainTab(MainTab.AI));
        binding.actCmd.setOnClickListener(v -> {
            boolean show = binding.scrollSymbols.getVisibility() != View.VISIBLE;
            binding.scrollSymbols.setVisibility(show ? View.VISIBLE : View.GONE);
        });
        binding.actScrollLeft.setOnClickListener(v -> binding.scrollKeywords.smoothScrollBy(-240, 0));
        binding.actMore.setOnClickListener(v -> binding.scrollKeywords.smoothScrollBy(240, 0));
    }

    private void toggleDrawerGitPanel() {
        boolean showGit = binding.dpanelGit.getVisibility() != View.VISIBLE;
        binding.dpanelFiles.setVisibility(showGit ? View.GONE : View.VISIBLE);
        binding.dpanelGit.setVisibility(showGit ? View.VISIBLE : View.GONE);
        binding.tvExplorerTitle.setText(showGit ? "GITHUB" : "EXPLORER");
        if (showGit && gitHubController != null) {
            gitHubController.onTabOpened();
        }
    }

    public void switchMainTab(MainTab tab) {
        if (tab == MainTab.GIT) {
            drawerLayout.openDrawer(GravityCompat.START);
            binding.dpanelFiles.setVisibility(View.GONE);
            binding.dpanelGit.setVisibility(View.VISIBLE);
            binding.tvExplorerTitle.setText("GITHUB");
            if (gitHubController != null) gitHubController.onTabOpened();
            return;
        }
        if (tab == MainTab.EXPLORER) {
            drawerLayout.openDrawer(GravityCompat.START);
            binding.dpanelGit.setVisibility(View.GONE);
            binding.dpanelFiles.setVisibility(View.VISIBLE);
            binding.tvExplorerTitle.setText("EXPLORER");
            return;
        }
        currentMainTab = tab;
        binding.layoutTabEditor.setVisibility(tab == MainTab.EDITOR ? View.VISIBLE : View.GONE);
        binding.terminalSection.setVisibility(tab == MainTab.TERMINAL ? View.VISIBLE : View.GONE);
        binding.tabAi.getRoot().setVisibility(tab == MainTab.AI ? View.VISIBLE : View.GONE);

        int activeColor = prefs.getInt("app_accent_color", android.graphics.Color.parseColor("#5B9DF5"));
        int mutedColor = android.graphics.Color.parseColor("#7C8290");

        updateNavHighlight(binding.indEditor, binding.ivNavEditor, binding.tvNavEditor, tab == MainTab.EDITOR, activeColor, mutedColor);
        updateNavHighlight(binding.indAi, binding.ivNavAi, binding.tvNavAi, tab == MainTab.AI, activeColor, mutedColor);
        updateNavHighlight(binding.indTerminal, binding.ivNavTerminal, binding.tvNavTerminal, tab == MainTab.TERMINAL, activeColor, mutedColor);

        if (tab == MainTab.TERMINAL) {
            binding.terminalView.post(() -> binding.terminalView.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void updateNavHighlight(View indicator, ImageView icon, TextView label, boolean active, int activeColor, int mutedColor) {
        indicator.setVisibility(active ? View.VISIBLE : View.INVISIBLE);
        icon.setColorFilter(active ? activeColor : mutedColor);
        label.setTextColor(active ? activeColor : mutedColor);
        label.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private void setupEditor() {
        float savedFontSize = prefs.getFloat("font_size", 14.5f);
        boolean savedWordWrap = prefs.getBoolean("word_wrap", true);
        String savedFontFamily = prefs.getString("font_family", "Monospace (Default)");
        String savedTheme = prefs.getString("editor_theme", "VS Code Dark");
        boolean savedAutoClose = prefs.getBoolean("auto_close", true);
        boolean savedJavaCaseFix = prefs.getBoolean("java_case_fix", true);

        binding.codeEditor.setFontSizeSp(savedFontSize);
        binding.codeEditor.setTypeface(getTypefaceForFont(savedFontFamily));
        binding.codeEditor.setHorizontallyScrolling(!savedWordWrap);
        binding.codeEditor.setAutoCloseEnabled(savedAutoClose);
        binding.codeEditor.setJavaCaseFixEnabled(savedJavaCaseFix);

        com.rajkumar.codereditor.ui.SyntaxHighlighter.Theme currentTheme = com.rajkumar.codereditor.ui.SyntaxHighlighter.getThemeByName(savedTheme);
        com.rajkumar.codereditor.ui.SyntaxHighlighter.setActiveTheme(currentTheme);
        binding.codeEditor.applyTheme(currentTheme);

        binding.codeEditor.setOnFontSizeChangeListener(newSizeSp -> {
            prefs.edit().putFloat("font_size", newSizeSp).apply();
        });

        // VS Code / Notepad++ style floating IntelliSense Auto-Complete
        autoCompleteManager = new CodeAutoCompleteManager(binding.codeEditor, suggestion -> {
            binding.codeEditor.completeKeyword(suggestion);
        });

        binding.codeEditor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (isUpdatingText) return;
                isUpdatingText = true;
                String lang = currentFSNode != null ? currentFSNode.getName() : (currentFile != null ? currentFile.getName() : "C++");
                SyntaxHighlighter.highlight(s, lang);
                isUpdatingText = false;

                // Show floating IntelliSense popup at cursor
                String prefix = binding.codeEditor.getCurrentWordPrefix();
                autoCompleteManager.update(prefix, lang);
                updateEditorStatusBar();
            }
        });
    }

    private void setupEditorTabs() {
        editorTabsAdapter = new EditorTabsAdapter(new EditorTabsAdapter.OnTabActionListener() {
            @Override
            public void onTabClick(FSNode node) {
                loadFile(node, false);
            }

            @Override
            public void onTabClose(FSNode node, int position) {
                saveCurrentFile();
                FSNode newActive = editorTabsAdapter.closeTab(node);
                if (newActive != null) {
                    loadFile(newActive, false);
                } else {
                    currentFSNode = null;
                    currentFile = null;
                    isUpdatingText = true;
                    binding.codeEditor.setText("");
                    isUpdatingText = false;
                    binding.tvProjectTitle.setText("Code Editor");
                    binding.tvActiveFile.setText("No file open");
                    binding.tvActiveFile.setVisibility(View.VISIBLE);
                    binding.llKeywords.removeAllViews();
                    if (explorerAdapter != null) {
                        explorerAdapter.setActiveFileKey(null);
                    }
                }
            }
        });

        LinearLayoutManager lm = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        binding.rvEditorTabs.setLayoutManager(lm);
        binding.rvEditorTabs.setAdapter(editorTabsAdapter);
    }

    private void setupTwoTierBottomBar() {
        float density = getResources().getDisplayMetrics().density;

        // Tier 1: Reference Keywords
        binding.llKeywords.removeAllViews();
        String activeFileName = currentFSNode != null ? currentFSNode.getName() : (currentFile != null ? currentFile.getName() : "main.cpp");
        String[] keywords = getKeywordsForLanguage(activeFileName);

        for (String kw : keywords) {
            TextView tv = new TextView(this);
            tv.setText(kw);
            tv.setTextColor(Color.parseColor("#5B9DF5"));
            tv.setTextSize(13.5f);
            tv.setTypeface(Typeface.MONOSPACE);
            tv.setPadding((int) (10 * density), 0, (int) (10 * density), 0);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setBackgroundResource(android.R.drawable.list_selector_background);
            tv.setClickable(true);
            tv.setFocusable(true);
            tv.setOnClickListener(v -> binding.codeEditor.insertKeyword(kw));
            binding.llKeywords.addView(tv);
        }

        // Tier 2: Symbols
        binding.llSymbols.removeAllViews();
        String[] symbols = {
                "Tab", ".", ":", ";", ",", "=",
                "{}", "()", "[]",
                "{", "}", "(", ")", "[", "]",
                "\"", "'", "/", "\\",
                "+", "-", "*", "%", "!", "&", "|",
                "<", ">", "?", "@", "#", "$", "_", "^", "~", "`",
                "->", "=>", "::"
        };

        for (String sym : symbols) {
            TextView tv = new TextView(this);
            tv.setText(sym);
            tv.setTextColor(Color.parseColor("#ECECEC"));
            tv.setTextSize(14f);
            tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tv.setPadding((int) (12 * density), 0, (int) (12 * density), 0);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setBackgroundResource(android.R.drawable.list_selector_background);
            tv.setClickable(true);
            tv.setFocusable(true);
            tv.setOnClickListener(v -> binding.codeEditor.insertSymbol(sym));
            binding.llSymbols.addView(tv);
        }
    }

    private String[] getKeywordsForLanguage(String fileName) {
        String lower = fileName != null ? fileName.replaceAll("\\s+", "").toLowerCase() : "";
        if (lower.endsWith(".rs")) {
            return new String[]{"fn", "let", "mut", "struct", "enum", "use", "pub", "mod", "trait", "async", "match", "for", "while", "return", "println!"};
        } else if (lower.endsWith(".py")) {
            return new String[]{"def", "class", "import", "from", "return", "if", "elif", "else", "for", "while", "print", "in", "try", "except"};
        } else if (lower.endsWith(".java")) {
            return new String[]{"public", "class", "static", "void", "main", "return", "if", "else", "for", "while", "new", "System.out.println"};
        } else if (lower.endsWith(".js") || lower.endsWith(".ts")) {
            return new String[]{"const", "let", "var", "function", "return", "if", "else", "for", "while", "import", "export", "class", "console.log"};
        } else if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            return new String[]{"<div>", "<span>", "<p>", "<h1>", "<script>", "<link>", "<style>", "class=", "id=", "src=", "href="};
        } else if (lower.endsWith(".sql")) {
            return new String[]{"SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "CREATE", "TABLE", "JOIN", "GROUP BY", "ORDER BY", "HAVING", "UPDATE", "DELETE"};
        } else {
            // C / C++ Default
            return new String[]{"include", "class", "struct", "public", "private", "int", "void", "return", "if", "else", "for", "while", "std", "cout", "cin", "vector", "string"};
        }
    }

    private void setupDrawerAndExplorers() {
        explorerAdapter = new ExplorerTreeAdapter(this, new ExplorerTreeAdapter.OnExplorerNodeListener() {
            @Override
            public void onFileClick(FSNode node) {
                drawerLayout.closeDrawer(GravityCompat.START);
                loadFile(node, true);
                switchMainTab(MainTab.EDITOR);
            }

            @Override
            public void onFileLongClick(FSNode node) {
                showRenameFileDialog(node);
            }

            @Override
            public void onFileDelete(FSNode node) {
                showDeleteFileDialog(node);
            }

            @Override
            public void onFolderClick(FSNode node, boolean isExpanded) {
                explorerAdapter.toggleFolder(node);
            }

            @Override
            public void onFolderLongClick(FSNode node, View anchorView) {
                showFolderPopupMenu(node, anchorView);
            }

            @Override
            public void onFolderDelete(FSNode node) {
                showDeleteFolderDialog(node);
            }
        });

        binding.rvExplorer.setLayoutManager(new LinearLayoutManager(this));
        binding.rvExplorer.setAdapter(explorerAdapter);
        binding.tabExplorer.rvExplorerTab.setLayoutManager(new LinearLayoutManager(this));
        binding.tabExplorer.rvExplorerTab.setAdapter(explorerAdapter);

        // Header Action: Search
        binding.btnExplorerSearch.setOnClickListener(v -> toggleSearchBar());
        binding.btnSearchClear.setOnClickListener(v -> closeSearchBar());
        binding.etExplorerSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int count, int after) {
                explorerAdapter.setSearchQuery(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Header Action: Add File / Folder
        binding.btnExplorerAdd.setOnClickListener(this::showAddDropdown);

        // Header Action: More Options (Three-Dot Menu)
        binding.btnExplorerMore.setOnClickListener(this::showMoreDropdown);

        // Load project
        projectViewModel.getAllProjects().observe(this, projects -> {
            if (isProjectInitialLoadDone) return;
            isProjectInitialLoadDone = true;

            // Check if user previously had a file open
            String lastFilePath = prefs.getString("last_active_file_path", null);
            if (lastFilePath != null) {
                File lastFile = new File(lastFilePath);
                if (lastFile.exists()) {
                    File parent = lastFile.getParentFile();
                    if (parent != null && parent.exists()) {
                        currentProject = new Project(parent.getName(), "Auto", parent.getAbsolutePath());
                        binding.tvProjectSubtitle.setText(parent.getName().toUpperCase());
                        binding.tabExplorer.tvExpTabSubtitle.setText(parent.getName().toUpperCase());
                        explorerAdapter.setRootDirectory(parent);
                        loadFile(FSNode.fromFile(lastFile), true);
                        return;
                    }
                }
            }

            if (currentProject == null || currentProject.path.contains("Download") || !new File(currentProject.path).exists()) {
                openNovaFullStackStarter(false);
            } else {
                updateAppTitle(currentProject.language);
                loadProject(currentProject);
            }
        });
    }

    private void initActivityLaunchers() {
        voiceInputLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        java.util.ArrayList<String> matches = result.getData()
                                .getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
                        if (matches != null && !matches.isEmpty() && aiAgentController != null) {
                            aiAgentController.appendSpokenText(matches.get(0));
                        }
                    }
                }
        );

        attachmentPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        if (aiAgentController != null) {
                            aiAgentController.handleSelectedAttachment(result.getData().getData());
                        }
                    }
                }
        );

        folderPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            try {
                                getContentResolver().takePersistableUriPermission(
                                        uri,
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                );
                            } catch (Exception ignored) {}

                            DocumentFile docFolder = null;
                            try {
                                docFolder = DocumentFile.fromTreeUri(this, uri);
                            } catch (Exception ignored) {}

                            File localFolder = resolveFileFromUri(uri);
                            String folderName = docFolder != null && docFolder.getName() != null ? docFolder.getName()
                                    : (localFolder != null ? localFolder.getName() : "Folder");

                            FSNode rootNode = new FSNode(localFolder, docFolder, uri, folderName, true);
                            explorerAdapter.addExternalFSNode(rootNode);

                            FSNode firstCode = FSNode.findFirstCodeFile(this, rootNode);
                            if (firstCode != null) {
                                loadFile(firstCode, true);
                            }
                            drawerLayout.closeDrawer(GravityCompat.START);
                            Toast.makeText(this, "Opened folder: " + folderName, Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        );

        filePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            handlePickedFileUri(uri);
                        }
                    }
                }
        );
    }

    private void toggleSearchBar() {
        if (binding.layoutSearchBar.getVisibility() == View.VISIBLE) {
            closeSearchBar();
        } else {
            binding.layoutSearchBar.setVisibility(View.VISIBLE);
            binding.etExplorerSearch.requestFocus();
        }
    }

    private void closeSearchBar() {
        binding.etExplorerSearch.setText("");
        binding.layoutSearchBar.setVisibility(View.GONE);
        explorerAdapter.setSearchQuery("");
    }

    private void showAddDropdown(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "📄 New File");
        popup.getMenu().add(0, 2, 1, "📁 New Folder");
        popup.getMenu().add(0, 3, 2, "📂 Open Folder (Device Storage)");
        popup.getMenu().add(0, 4, 3, "📄 Open File (Device Storage)");
        popup.setOnMenuItemClickListener(item -> {
            File baseDir = currentProject != null ? new File(currentProject.path) : new File(termuxEnv.getProjectsPath());
            if (item.getItemId() == 1) {
                showCreateFileDialog(FSNode.fromFile(baseDir));
            } else if (item.getItemId() == 2) {
                showCreateFolderDialog(FSNode.fromFile(baseDir));
            } else if (item.getItemId() == 3) {
                launchSystemFolderPicker();
            } else if (item.getItemId() == 4) {
                launchSystemFilePicker();
            }
            return true;
        });
        popup.show();
    }

    private void launchSystemFolderPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            new AlertDialog.Builder(this)
                    .setTitle("📁 Storage Access (Recommended)")
                    .setMessage("For direct execution and editing phone folders, consider allowing 'All files access'.\n\nTap 'Allow' to open settings, or 'Continue' to pick folder right away.")
                    .setPositiveButton("Allow", (d, w) -> {
                        try {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                            intent.setData(Uri.parse("package:" + getPackageName()));
                            startActivity(intent);
                        } catch (Exception e) {
                            try {
                                Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                                startActivity(intent);
                            } catch (Exception ignored) {}
                        }
                    })
                    .setNegativeButton("Continue", (d, w) -> openFolderPickerIntent())
                    .show();
        } else {
            openFolderPickerIntent();
        }
    }

    private void openFolderPickerIntent() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try {
            folderPickerLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open system file picker: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void launchSystemFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            filePickerLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open system file picker: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private File resolveFileFromUri(Uri treeUri) {
        if (treeUri == null) return null;
        String docId = null;
        try {
            docId = DocumentsContract.getTreeDocumentId(treeUri);
        } catch (Exception ignored) {}
        if (docId == null) {
            docId = treeUri.getPath();
        }
        if (docId == null) return null;

        try {
            docId = Uri.decode(docId);
        } catch (Exception ignored) {}

        if (docId.startsWith("raw:")) {
            File rawFile = new File(docId.substring(4));
            if (rawFile.exists()) return rawFile;
        }

        if (docId.contains("primary:")) {
            String relative = docId.substring(docId.indexOf("primary:") + 8);
            File f = new File(Environment.getExternalStorageDirectory(), relative);
            if (f.exists()) return f;
            File f2 = new File("/storage/emulated/0/", relative);
            if (f2.exists()) return f2;
            return f;
        } else if (docId.contains(":")) {
            String[] parts = docId.split(":");
            if (parts.length > 1) {
                String volume = parts[0];
                if (volume.contains("/")) {
                    volume = volume.substring(volume.lastIndexOf('/') + 1);
                }
                String relative = parts[1];
                File storage = new File("/storage/" + volume + "/" + relative);
                if (storage.exists()) return storage;
            }
        }
        return null;
    }

    private void handlePickedFileUri(Uri uri) {
        try {
            String fileName = "imported_file";
            android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIndex != -1) {
                    fileName = cursor.getString(nameIndex);
                }
                cursor.close();
            }

            File targetDir = currentProject != null ? new File(currentProject.path) : new File(termuxEnv.getProjectsPath(), "CppStarter");
            if (!targetDir.exists()) targetDir.mkdirs();
            File targetFile = new File(targetDir, fileName);

            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new java.io.FileOutputStream(targetFile)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            explorerAdapter.rebuildTree();
            loadFile(FSNode.fromFile(targetFile), true);
            drawerLayout.closeDrawer(GravityCompat.START);
            Toast.makeText(this, "Opened " + fileName, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error opening file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void resetToCppStarter() {
        File starterDir = new File(termuxEnv.getProjectsPath(), "CppStarter");
        if (!starterDir.exists()) {
            starterDir.mkdirs();
        }
        File mainCpp = new File(starterDir, "main.cpp");
        if (!mainCpp.exists()) {
            try (FileWriter writer = new FileWriter(mainCpp)) {
                writer.write(TemplateManager.getTemplate("main.cpp"));
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        currentProject = new Project("CppStarter", "C++", starterDir.getAbsolutePath());
        binding.tvProjectSubtitle.setText("CPPSTARTER");
        binding.tabExplorer.tvExpTabSubtitle.setText("CPPSTARTER");
        explorerAdapter.clearExternalFolders();
        explorerAdapter.setRootDirectory(starterDir);
        if (editorTabsAdapter != null) {
            editorTabsAdapter.clearTabs();
        }
        loadFile(FSNode.fromFile(mainCpp), true);
        drawerLayout.closeDrawer(GravityCompat.START);
        Toast.makeText(this, "Switched to CppStarter", Toast.LENGTH_SHORT).show();
    }

    private void showMoreDropdown(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        boolean isLinuxInstalled = com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.isInstalled(this);
        popup.getMenu().add(0, 1, 0, ">_ Open Terminal");
        popup.getMenu().add(0, 13, 1, DevServerForegroundService.isBackendRunning()
                ? "⏹️ Stop Full-Stack Server" : "🚀 Run Full-Stack (npm run dev)");
        popup.getMenu().add(0, 2, 2, isLinuxInstalled ? "⚡ Reinstall Linux Environment" : "⚡ Install Linux Environment");
        popup.getMenu().add(0, 3, 3, "🎨 Editor Settings & Themes");
        popup.getMenu().add(0, 12, 4, "🔐 GitHub Token Vault");
        popup.getMenu().add(0, 4, 5, "🛠️ Compiler Setup Guide");
        popup.getMenu().add(0, 11, 6, "📋 Languages & File Names (43+)");
        popup.getMenu().add(0, 5, 7, "📜 Open Source Licenses & Credits");
        popup.getMenu().add(0, 6, 8, "ℹ️ About Code Editor");
        popup.getMenu().add(0, 7, 9, "🔄 Restart");
        popup.getMenu().add(0, 10, 10, "🌐 Official Website");
        popup.getMenu().add(0, 9, 11, "🔎 Check Latest Version");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    drawerLayout.closeDrawer(GravityCompat.START);
                    switchMainTab(MainTab.TERMINAL);
                    break;
                case 13:
                    drawerLayout.closeDrawer(GravityCompat.START);
                    if (DevServerForegroundService.isBackendRunning()) {
                        DevServerForegroundService.stopBackend(this);
                        binding.terminalView.appendOutput("\n\u001B[33m⏹️ Full-Stack Server stopped.\u001B[0m\n");
                        Toast.makeText(this, "Full-Stack Server stopped", Toast.LENGTH_SHORT).show();
                    } else {
                        File fsRoot = findPackageJsonRoot(currentProject != null ? new File(currentProject.path) : null);
                        if (fsRoot == null && currentFile != null) {
                            fsRoot = findPackageJsonRoot(currentFile.getParentFile());
                        }
                        if (fsRoot == null) {
                            openNovaFullStackStarter(false);
                            fsRoot = new File(termuxEnv.getProjectsPath(), "NovaFullStack");
                        }
                        runFullStackProject(fsRoot);
                    }
                    break;
                case 2:
                    showBootstrapInstallDialog();
                    break;
                case 3:
                    showEditorSettingsDialog();
                    break;
                case 12:
                    drawerLayout.closeDrawer(GravityCompat.START);
                    showTokensVaultDialog();
                    break;
                case 4:
                    showCompilerGuideDialog();
                    break;
                case 11:
                    drawerLayout.closeDrawer(GravityCompat.START);
                    ProGuidesDialogHelper.showLanguageAndSqlGuide(this, (langName, fileName) -> createStarterFileFromPicker(fileName));
                    break;
                case 5:
                    showLicensesDialog();
                    break;
                case 6:
                    showAboutDialog();
                    break;
                case 7:
                    showRestartConfirmDialog();
                    break;
                case 10:
                    com.rajkumar.codereditor.util.AppUpdateManager.openWebsite(this);
                    break;
                case 9:
                    com.rajkumar.codereditor.util.AppUpdateManager.checkLatestVersion(this);
                    break;
            }
            return true;
        });
        popup.show();
    }

    private void showRestartConfirmDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Restart Environment")
                .setMessage("Are you sure you want to restart?\n\nAll temporary editor files and project data will be reset. Your installed compilers and Linux packages will remain safe and intact.")
                .setPositiveButton("Restart", (dialog, which) -> performRestart())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performRestart() {
        try {
            File starterDir = new File(termuxEnv.getProjectsPath(), "CppStarter");
            if (starterDir.exists()) {
                File[] files = starterDir.listFiles();
                if (files != null) {
                    for (File f : files) {
                        deleteRecursively(f);
                    }
                }
            } else {
                starterDir.mkdirs();
            }

            File mainCpp = new File(starterDir, "main.cpp");
            try (FileWriter writer = new FileWriter(mainCpp)) {
                writer.write(TemplateManager.getTemplate("main.cpp"));
            } catch (IOException e) {
                e.printStackTrace();
            }

            currentProject = new Project("CppStarter", "C++", starterDir.getAbsolutePath());
            binding.tvProjectSubtitle.setText("CPPSTARTER");
            explorerAdapter.clearExternalFolders();
            explorerAdapter.setRootDirectory(starterDir);
            if (editorTabsAdapter != null) {
                editorTabsAdapter.clearTabs();
            }
            loadFile(FSNode.fromFile(mainCpp), true);
            drawerLayout.closeDrawer(GravityCompat.START);
            prefs.edit().remove("last_active_file_path").apply();
            Toast.makeText(this, "Environment restarted successfully", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Restart error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteRecursively(File fileOrDir) {
        if (fileOrDir != null && fileOrDir.exists()) {
            if (fileOrDir.isDirectory()) {
                File[] children = fileOrDir.listFiles();
                if (children != null) {
                    for (File child : children) {
                        deleteRecursively(child);
                    }
                }
            }
            fileOrDir.delete();
        }
    }

    private void showBootstrapInstallDialog() {
        if (com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.isInstalled(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Embedded Linux Environment")
                    .setMessage("The embedded Linux environment is installed and operational!\n\nYou can run packages and compilers in the terminal:\n• pkg install clang (C/C++)\n• pkg install python (Python 3)\n• pkg install nodejs (JavaScript)")
                    .setPositiveButton("OK", null)
                    .setNeutralButton("Reinstall", (dialog, which) -> startBootstrapInstallation())
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("⚡ Install Linux Environment")
                    .setMessage("Install the official embedded Linux package system (~31 MB)?\n\n• Installs bash, apt, and pkg package manager\n• Offline compilers: Clang (C/C++), Python, Node.js\n• Runs 100% inside this app without third-party apps")
                    .setPositiveButton("Install Now", (dialog, which) -> startBootstrapInstallation())
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    private void startBootstrapInstallation() {
        android.app.ProgressDialog progress = new android.app.ProgressDialog(this);
        progress.setTitle("Installing Linux Environment");
        progress.setMessage("Connecting to repository...");
        progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        progress.setMax(100);
        progress.setCancelable(false);
        progress.show();

        com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.install(this, new com.rajkumar.codereditor.terminal.TermuxBootstrapInstaller.InstallCallback() {
            @Override
            public void onProgress(String status, int percentage) {
                runOnUiThread(() -> {
                    progress.setMessage(status);
                    progress.setProgress(percentage);
                });
            }

            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    if (progress.isShowing()) progress.dismiss();
                    Toast.makeText(MainActivity.this, "Linux environment installed successfully!", Toast.LENGTH_LONG).show();
                    termuxEnv.clearAptLocks();
                    if (terminalSession != null) {
                        terminalSession.restart(
                                termuxEnv.getDefaultShell(),
                                termuxEnv.getHomePath(),
                                termuxEnv.getEnvironment()
                        );
                    }
                    switchMainTab(MainTab.TERMINAL);
                    binding.terminalView.appendOutput("\n\u001B[32m[Linux Environment Ready - " + termuxEnv.getDefaultShell() + "]\u001B[0m\n");
                    binding.terminalView.appendOutput("\u001B[36mTry: 'pkg install clang' or 'pkg install python'\u001B[0m\n");
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    if (progress.isShowing()) progress.dismiss();
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Installation Failed")
                            .setMessage("Error during installation:\n" + error + "\n\nPlease check your internet connection and try again.")
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        });
    }

    private void showToolchainInstallDialog(String pkgOrTarget, Runnable onComplete) {
        String displayName = com.rajkumar.codereditor.terminal.ToolchainInstaller.getDisplayName(pkgOrTarget);
        android.app.ProgressDialog progress = new android.app.ProgressDialog(this);
        progress.setTitle("Installing " + displayName);
        progress.setMessage("Connecting to GitHub CDN...");
        progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        progress.setMax(100);
        progress.setCancelable(false);
        progress.show();

        switchMainTab(MainTab.TERMINAL);
        binding.terminalView.appendOutput("\n\u001B[36m==> TermCode Package Manager: Installing " + displayName + "...\u001B[0m\n");
        binding.terminalView.appendOutput("\u001B[33mConnecting to TermCode GitHub CDN...\u001B[0m\n");

        com.rajkumar.codereditor.terminal.ToolchainInstaller.install(this, pkgOrTarget, new com.rajkumar.codereditor.terminal.ToolchainInstaller.InstallCallback() {
            @Override
            public void onProgress(String status, int percentage) {
                runOnUiThread(() -> {
                    progress.setMessage(status);
                    progress.setProgress(percentage);
                });
            }

            @Override
            public void onSuccess(String target, String name) {
                runOnUiThread(() -> {
                    progress.setProgress(100);
                    progress.setMessage("Library is installed successfully!");
                    binding.terminalView.appendOutput("\u001B[32m✔ Library is installed successfully!\u001B[0m\n");
                    binding.terminalView.post(() -> binding.terminalView.fullScroll(View.FOCUS_DOWN));
                    Toast.makeText(MainActivity.this, "Library is installed successfully!", Toast.LENGTH_SHORT).show();

                    binding.terminalView.postDelayed(() -> {
                        if (progress.isShowing()) progress.dismiss();
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    }, 650);
                });
            }

            @Override
            public void onError(String target, String error) {
                runOnUiThread(() -> {
                    if (progress.isShowing()) progress.dismiss();
                    binding.terminalView.appendOutput("\u001B[31m✘ Error installing " + displayName + ": " + error + "\u001B[0m\n");
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Installation Failed")
                            .setMessage("Failed to install " + displayName + ":\n" + error + "\n\nPlease check your internet connection and try again.")
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        });
    }

    private void showFolderPopupMenu(FSNode folder, View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "📄 New File in " + folder.getName());
        popup.getMenu().add(0, 2, 1, "📁 New Folder in " + folder.getName());
        popup.getMenu().add(0, 3, 2, "🗑️ Remove / Delete Folder");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    showCreateFileDialog(folder);
                    break;
                case 2:
                    showCreateFolderDialog(folder);
                    break;
                case 3:
                    showDeleteFolderDialog(folder);
                    break;
            }
            return true;
        });
        popup.show();
    }

    private void showCreateFileDialog(FSNode parentNode) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_simple_input, null);
        TextView tvHint = view.findViewById(R.id.tv_dialog_hint);
        EditText etInput = view.findViewById(R.id.et_dialog_input);

        tvHint.setText("Create new file in: " + parentNode.getName());
        etInput.setHint("e.g. Main.java, index.html, script.py");

        new AlertDialog.Builder(this)
                .setTitle("New File")
                .setView(view)
                .setPositiveButton("Create", (dialog, which) -> {
                    String rawName = etInput.getText().toString().trim();
                    if (!rawName.isEmpty()) {
                        String name = rawName.replaceAll("\\s*\\.\\s*", ".");
                        FSNode newFileNode = parentNode.createChildFile(this, name);
                        if (newFileNode != null) {
                            String template = TemplateManager.getTemplate(name);
                            newFileNode.writeContent(this, template);
                            explorerAdapter.rebuildTree();
                            loadFile(newFileNode, true);
                            Toast.makeText(this, "Created " + name, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Could not create file", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCreateFolderDialog(FSNode parentNode) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_simple_input, null);
        TextView tvHint = view.findViewById(R.id.tv_dialog_hint);
        EditText etInput = view.findViewById(R.id.et_dialog_input);

        tvHint.setText("Create folder in: " + parentNode.getName());
        etInput.setHint("Folder name (e.g. src, components)");

        new AlertDialog.Builder(this)
                .setTitle("New Folder")
                .setView(view)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name = etInput.getText().toString().trim();
                    if (!name.isEmpty()) {
                        FSNode newDirNode = parentNode.createChildFolder(this, name);
                        if (newDirNode != null) {
                            explorerAdapter.rebuildTree();
                            Toast.makeText(this, "Created folder: " + name, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Could not create folder", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRenameFileDialog(FSNode node) {
        if (node.getFile() == null) {
            Toast.makeText(this, "Rename not supported for cloud files", Toast.LENGTH_SHORT).show();
            return;
        }
        File file = node.getFile();
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_simple_input, null);
        TextView tvHint = view.findViewById(R.id.tv_dialog_hint);
        EditText etInput = view.findViewById(R.id.et_dialog_input);

        tvHint.setText("Rename file:");
        etInput.setText(file.getName());
        etInput.selectAll();

        new AlertDialog.Builder(this)
                .setTitle("Rename File")
                .setView(view)
                .setPositiveButton("Rename", (dialog, which) -> {
                    String newName = etInput.getText().toString().trim();
                    if (!newName.isEmpty() && !newName.equals(file.getName())) {
                        File dest = new File(file.getParentFile(), newName);
                        if (file.renameTo(dest)) {
                            if (editorTabsAdapter != null) {
                                editorTabsAdapter.closeTab(node);
                            }
                            FSNode renamedNode = FSNode.fromFile(dest);
                            if (currentFile != null && currentFile.getAbsolutePath().equals(file.getAbsolutePath())) {
                                currentFile = dest;
                                currentFSNode = renamedNode;
                                binding.tvActiveFile.setText(dest.getName());
                            }
                            explorerAdapter.rebuildTree();
                            loadFile(renamedNode, true);
                            Toast.makeText(this, "Renamed to " + newName, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDeleteFileDialog(FSNode node) {
        new AlertDialog.Builder(this)
                .setTitle("Delete File")
                .setMessage("Are you sure you want to delete " + node.getName() + "?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (editorTabsAdapter != null) {
                        editorTabsAdapter.closeTab(node);
                    }
                    if (node.delete(this)) {
                        Toast.makeText(this, "Deleted " + node.getName(), Toast.LENGTH_SHORT).show();
                        explorerAdapter.rebuildTree();
                        if (currentFSNode != null && currentFSNode.getKey().equals(node.getKey())) {
                            FSNode next = editorTabsAdapter != null ? editorTabsAdapter.getActiveNode() : null;
                            if (next != null) {
                                loadFile(next, false);
                            } else {
                                resetToCppStarter();
                            }
                        }
                    } else {
                        Toast.makeText(this, "Could not delete file", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDeleteFolderDialog(FSNode folder) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Folder")
                .setMessage("Are you sure you want to delete folder '" + folder.getName() + "' and its contents?")
                .setPositiveButton("Delete Permanently", (dialog, which) -> {
                    explorerAdapter.removeExternalFSNode(folder);
                    folder.delete(this);
                    explorerAdapter.rebuildTree();
                    Toast.makeText(this, "Folder deleted permanently", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Remove from Explorer", (dialog, which) -> {
                    explorerAdapter.removeExternalFSNode(folder);
                    explorerAdapter.rebuildTree();
                    Toast.makeText(this, "Folder removed from explorer", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static Typeface getTypefaceForFont(String fontName) {
        if (fontName == null) return Typeface.MONOSPACE;
        switch (fontName) {
            case "Roboto Mono (Clean)":
                return Typeface.create("sans-serif-monospace", Typeface.NORMAL);
            case "Monospace Bold":
                return Typeface.create("monospace", Typeface.BOLD);
            case "Condensed Pro":
                return Typeface.create("sans-serif-condensed", Typeface.NORMAL);
            case "Sans-Serif Modern":
                return Typeface.create("sans-serif", Typeface.NORMAL);
            case "Serif Editorial":
                return Typeface.create("serif", Typeface.NORMAL);
            case "Casual Style":
                return Typeface.create("casual", Typeface.NORMAL);
            case "Monospace (Default)":
            default:
                return Typeface.MONOSPACE;
        }
    }

    private void showEditorSettingsDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_editor_settings, null);
        RadioGroup rgFontSize = view.findViewById(R.id.rg_font_size);
        RadioGroup rgAppThemeColor = view.findViewById(R.id.rg_app_theme_color);
        Spinner spinnerFontFamily = view.findViewById(R.id.spinner_font_family);
        Spinner spinnerEditorTheme = view.findViewById(R.id.spinner_editor_theme);
        SwitchMaterial switchWordWrap = view.findViewById(R.id.switch_word_wrap);
        SwitchMaterial switchAutoClose = view.findViewById(R.id.switch_auto_close);
        SwitchMaterial switchJavaCaseFix = view.findViewById(R.id.switch_java_case_fix);

        float currentSize = prefs.getFloat("font_size", 14.5f);
        boolean currentWrap = prefs.getBoolean("word_wrap", true);
        String currentFont = prefs.getString("font_family", "Monospace (Default)");
        String currentThemeName = prefs.getString("editor_theme", "VS Code Dark");
        boolean currentAutoClose = prefs.getBoolean("auto_close", true);
        boolean currentJavaCaseFix = prefs.getBoolean("java_case_fix", true);

        if (currentSize <= 12f) rgFontSize.check(R.id.rb_font_12);
        else if (currentSize <= 14f) rgFontSize.check(R.id.rb_font_14);
        else if (currentSize <= 16f) rgFontSize.check(R.id.rb_font_16);
        else if (currentSize <= 18f) rgFontSize.check(R.id.rb_font_18);
        else rgFontSize.check(R.id.rb_font_20);

        String[] fontOptions = new String[]{
                "Monospace (Default)",
                "Roboto Mono (Clean)",
                "Monospace Bold",
                "Condensed Pro",
                "Sans-Serif Modern",
                "Serif Editorial",
                "Casual Style"
        };

        ArrayAdapter<String> fontAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, fontOptions) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(Color.WHITE);
                    ((TextView) v).setTextSize(13);
                    ((TextView) v).setTypeface(getTypefaceForFont(fontOptions[position]));
                }
                return v;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View v = super.getDropDownView(position, convertView, parent);
                v.setBackgroundColor(Color.parseColor("#262626"));
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(Color.WHITE);
                    ((TextView) v).setPadding(28, 28, 28, 28);
                    ((TextView) v).setTypeface(getTypefaceForFont(fontOptions[position]));
                }
                return v;
            }
        };
        fontAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFontFamily.setAdapter(fontAdapter);

        for (int i = 0; i < fontOptions.length; i++) {
            if (fontOptions[i].equals(currentFont)) {
                spinnerFontFamily.setSelection(i);
                break;
            }
        }

        String[] themeOptions = new String[]{
                "VS Code Dark",
                "Dracula",
                "Monokai Pro",
                "One Dark Pro",
                "Matrix Neon"
        };

        ArrayAdapter<String> themeAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, themeOptions) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(Color.WHITE);
                    ((TextView) v).setTextSize(13);
                }
                return v;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View v = super.getDropDownView(position, convertView, parent);
                v.setBackgroundColor(Color.parseColor("#262626"));
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(Color.WHITE);
                    ((TextView) v).setPadding(28, 28, 28, 28);
                }
                return v;
            }
        };
        themeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerEditorTheme.setAdapter(themeAdapter);

        for (int i = 0; i < themeOptions.length; i++) {
            if (themeOptions[i].equals(currentThemeName)) {
                spinnerEditorTheme.setSelection(i);
                break;
            }
        }

        switchWordWrap.setChecked(currentWrap);
        switchAutoClose.setChecked(currentAutoClose);
        switchJavaCaseFix.setChecked(currentJavaCaseFix);

        int savedAcc = prefs.getInt("app_accent_color", Color.parseColor("#5B9DF5"));
        if (savedAcc == Color.parseColor("#6EE7B7")) rgAppThemeColor.check(R.id.rb_acc_green);
        else if (savedAcc == Color.parseColor("#FDA4AF")) rgAppThemeColor.check(R.id.rb_acc_pink);
        else if (savedAcc == Color.parseColor("#C4B5FD")) rgAppThemeColor.check(R.id.rb_acc_purple);
        else rgAppThemeColor.check(R.id.rb_acc_blue);

        new AlertDialog.Builder(this)
                .setTitle("⚙️ Editor Settings & Themes")
                .setView(view)
                .setPositiveButton("Done", (dialog, which) -> {
                    float newSize = 14.5f;
                    int checkedId = rgFontSize.getCheckedRadioButtonId();
                    if (checkedId == R.id.rb_font_12) newSize = 12f;
                    else if (checkedId == R.id.rb_font_14) newSize = 14f;
                    else if (checkedId == R.id.rb_font_16) newSize = 16f;
                    else if (checkedId == R.id.rb_font_18) newSize = 18f;
                    else if (checkedId == R.id.rb_font_20) newSize = 20f;

                    int newAccent = Color.parseColor("#5B9DF5");
                    int accId = rgAppThemeColor.getCheckedRadioButtonId();
                    if (accId == R.id.rb_acc_green) newAccent = Color.parseColor("#6EE7B7");
                    else if (accId == R.id.rb_acc_pink) newAccent = Color.parseColor("#FDA4AF");
                    else if (accId == R.id.rb_acc_purple) newAccent = Color.parseColor("#C4B5FD");

                    String selectedFont = (String) spinnerFontFamily.getSelectedItem();
                    String selectedTheme = (String) spinnerEditorTheme.getSelectedItem();
                    boolean newWrap = switchWordWrap.isChecked();
                    boolean newAutoClose = switchAutoClose.isChecked();
                    boolean newJavaCaseFix = switchJavaCaseFix.isChecked();

                    prefs.edit()
                            .putFloat("font_size", newSize)
                            .putInt("app_accent_color", newAccent)
                            .putString("font_family", selectedFont)
                            .putBoolean("word_wrap", newWrap)
                            .putString("editor_theme", selectedTheme)
                            .putBoolean("auto_close", newAutoClose)
                            .putBoolean("java_case_fix", newJavaCaseFix)
                            .apply();

                    binding.codeEditor.setFontSizeSp(newSize);
                    binding.codeEditor.setTypeface(getTypefaceForFont(selectedFont));
                    binding.codeEditor.setHorizontallyScrolling(!newWrap);
                    binding.codeEditor.setAutoCloseEnabled(newAutoClose);
                    binding.codeEditor.setJavaCaseFixEnabled(newJavaCaseFix);

                    com.rajkumar.codereditor.ui.SyntaxHighlighter.Theme newTheme = com.rajkumar.codereditor.ui.SyntaxHighlighter.getThemeByName(selectedTheme);
                    com.rajkumar.codereditor.ui.SyntaxHighlighter.setActiveTheme(newTheme);
                    binding.codeEditor.applyTheme(newTheme);
                    binding.editorContainer.setBackgroundColor(newTheme.bgColor);
                    String activeLang = currentFSNode != null ? currentFSNode.getName() : "index.html";
                    binding.codeEditor.setCurrentLanguage(activeLang);
                    SyntaxHighlighter.highlight(binding.codeEditor.getText(), activeLang);

                    binding.indEditor.setBackgroundColor(newAccent);
                    binding.indAi.setBackgroundColor(newAccent);
                    binding.indTerminal.setBackgroundColor(newAccent);
                    binding.tvProjectTitle.setTextColor(Color.parseColor("#E6EDF3"));
                    if (editorTabsAdapter != null) editorTabsAdapter.setAccentColor(newAccent);
                    switchMainTab(currentMainTab);

                    Toast.makeText(this, "Theme & settings applied", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void makeAllTextSelectable(View v) {
        if (v instanceof TextView && !(v instanceof Button) && !(v instanceof EditText)) {
            ((TextView) v).setTextIsSelectable(true);
        } else if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                makeAllTextSelectable(vg.getChildAt(i));
            }
        }
    }

    private void showCompilerGuideDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_compiler_guide, null);
        makeAllTextSelectable(view);
        new AlertDialog.Builder(this)
                .setView(view)
                .setPositiveButton("Open Terminal", (dialog, which) -> {
                    drawerLayout.closeDrawer(GravityCompat.START);
                    switchMainTab(MainTab.TERMINAL);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showAboutDialog() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("CodeEditor IDE v" + BuildConfig.VERSION_NAME)
                .setMessage("An open-source, Linux-powered Android IDE (aarch64) with zero root required.\n\n" +
                        "• 43+ Supported Offline Languages, Compilers & Full-Stack:\n" +
                        "  - Systems: C, C++, Rust, Go, Zig, Nim, Crystal, Fortran, NASM, D (LDC), COBOL\n" +
                        "  - JVM & Mobile: Java (OpenJDK 21), Kotlin, Groovy, Scala 3, Swift, Dart\n" +
                        "  - Web & Full-Stack: React (JSX), Express (Node.js), TypeScript, Deno, Bun, Python 3, PHP, Ruby, Lua, Perl, Tcl, AWK, GNU Octave, HTML/CSS/JS\n" +
                        "  - Functional & Shells: Elixir, Erlang, Racket, Scheme (Guile), Common Lisp (SBCL), Forth, Gleam, Vala, Prolog, C# (Mono), Bash, Zsh, Fish, PowerShell\n\n" +
                        "• Full-Stack Dev Runner (npm install + npm run dev for React + Express)\n" +
                        "• Built-in Offline Web Sandbox (:8080 Localhost HTML/CSS/JS Server, DevTools Console, Mobile/Desktop & Source)\n" +
                        "• Built-in BYOK AI Coding Assistant (Encrypted AndroidKeyStore)\n" +
                        "• Flat-Dark Git & GitHub Integration (Clone, Pull, Commit, Push)\n" +
                        "• Built-in Termux Linux Terminal & SHA-256 Toolchain Manager\n" +
                        "• Floating IntelliSense Auto-Complete, Syntax Highlighting & Multi-Tab Editor\n\n" +
                        "• License: GNU GPL v3.0\n" +
                        "• Website: https://termcode-ide-website.pages.dev/\n" +
                        "• Indus Appstore: https://www.phonepeappstore.com/apps/education/code-editor/app.code.editor/\n" +
                        "• Source: https://github.com/raj40870-pixel/CodeEditor-IDE\n" +
                        "• Support: codeeditor.mobile.ide@gmail.com")
                .setPositiveButton("OK", null)
                .setNeutralButton("📜 Licenses", (d, which) -> showLicensesDialog())
                .show();
        TextView msg = dialog.findViewById(android.R.id.message);
        if (msg != null) msg.setTextIsSelectable(true);
    }

    private void showLicensesDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_licenses, null);
        makeAllTextSelectable(view);
        new AlertDialog.Builder(this)
                .setView(view)
                .setPositiveButton("Close", null)
                .show();
    }

    private void updateAppTitle(String language) {
        String lang = (language == null || language.isEmpty()) ? "CODE" : language;
        String fname = currentFSNode != null ? currentFSNode.getName()
                : (currentFile != null ? currentFile.getName() : "main.cpp");
        binding.tvProjectTitle.setText(fname);

        String lower = fname.toLowerCase();
        String badge = "<>";
        int badgeColor = Color.parseColor("#7AA2F7");
        if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            badge = "</>";
            badgeColor = Color.parseColor("#E06C75");
        } else if (lower.endsWith(".css")) {
            badge = "#";
            badgeColor = Color.parseColor("#61AFEF");
        } else if (lower.endsWith(".js") || lower.endsWith(".mjs")) {
            badge = "JS";
            badgeColor = Color.parseColor("#E5C07B");
        } else if (lower.endsWith(".json")) {
            badge = "{}";
            badgeColor = Color.parseColor("#98C379");
        } else if (lower.endsWith(".py")) {
            badge = "PY";
            badgeColor = Color.parseColor("#61AFEF");
        } else if (lower.endsWith(".java")) {
            badge = "JV";
            badgeColor = Color.parseColor("#E06C75");
        } else if (lower.endsWith(".cpp") || lower.endsWith(".c")) {
            badge = "C+";
            badgeColor = Color.parseColor("#569CD6");
        }
        binding.tvTopFileBadge.setText(badge);
        binding.tvTopFileBadge.setTextColor(badgeColor);
        binding.tvProjectTitle.setTextColor(Color.parseColor("#E6EDF3"));
        if (editorTabsAdapter != null) {
            editorTabsAdapter.setAccentColor(prefs.getInt("app_accent_color", Color.parseColor("#FFFFFF")));
        }
        updateEditorStatusBar(lang);
    }

    private void updateEditorStatusBar() {
        String fname = currentFSNode != null ? currentFSNode.getName() : "CODE";
        updateEditorStatusBar(fname.contains(".") ? fname.substring(fname.lastIndexOf('.') + 1).toUpperCase() : "TEXT");
    }

    private void updateEditorStatusBar(String langLabel) {
        if (binding == null || binding.codeEditor == null) return;
        String text = binding.codeEditor.getText() != null ? binding.codeEditor.getText().toString() : "";
        int sel = Math.max(0, Math.min(binding.codeEditor.getSelectionStart(), text.length()));
        int line = 1, col = 1;
        for (int i = 0; i < sel; i++) {
            if (text.charAt(i) == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
        }
        String trimmed = text.trim();
        int words = trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
        binding.tvStatusPos.setText("Ln " + line + ", Col " + col);
        binding.tvStatusWords.setText("Words: " + words);
        binding.tvStatusLang.setText("Sp: 4  " + langLabel.toUpperCase() + "  LF  UTF-8");
    }

    private int lastFindIndex = -1;
    private void findInEditor(String query, boolean forward) {
        String text = binding.codeEditor.getText() != null ? binding.codeEditor.getText().toString() : "";
        if (query == null || query.isEmpty()) {
            binding.tvFindCount.setText("0/0");
            lastFindIndex = -1;
            return;
        }
        String lowerText = text.toLowerCase();
        String lowerQ = query.toLowerCase();
        int total = 0, idx = 0;
        while ((idx = lowerText.indexOf(lowerQ, idx)) != -1) {
            total++;
            idx += lowerQ.length();
        }
        if (total == 0) {
            binding.tvFindCount.setText("0/0");
            return;
        }
        int pos = forward
                ? lowerText.indexOf(lowerQ, Math.max(0, lastFindIndex + 1))
                : lowerText.lastIndexOf(lowerQ, Math.max(0, lastFindIndex - 1));
        if (pos == -1) {
            pos = forward ? lowerText.indexOf(lowerQ) : lowerText.lastIndexOf(lowerQ);
        }
        if (pos >= 0) {
            lastFindIndex = pos;
            binding.codeEditor.setSelection(pos, Math.min(text.length(), pos + query.length()));
            binding.codeEditor.requestFocus();
            int matchNum = 1, scan = 0;
            while ((scan = lowerText.indexOf(lowerQ, scan)) != -1 && scan < pos) {
                matchNum++;
                scan += lowerQ.length();
            }
            binding.tvFindCount.setText(matchNum + "/" + total);
        }
    }

    private void showTokensVaultDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        d.setContentView(R.layout.dialog_tokens_vault);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        TextView btnClose = d.findViewById(R.id.btnVaultClose);
        EditText etGhToken = d.findViewById(R.id.etVaultGhToken);
        TextView tvGhStatus = d.findViewById(R.id.tvVaultGhStatus);
        TextView btnGhToggle = d.findViewById(R.id.btnVaultGhToggle);
        TextView btnGhClear = d.findViewById(R.id.btnVaultGhClear);
        TextView btnGhSave = d.findViewById(R.id.btnVaultGhSave);

        com.rajkumar.codereditor.util.SecureTokenVault ghVault = new com.rajkumar.codereditor.util.SecureTokenVault(this, "codeeditor_git_prefs");

        Runnable refresh = () -> {
            String gt = ghVault.getSecret("pat_token");
            tvGhStatus.setText(gt != null && !gt.isEmpty() ? "Encrypted PAT Saved" : "No Token");
        };
        refresh.run();

        btnClose.setOnClickListener(v -> d.dismiss());

        btnGhToggle.setOnClickListener(v -> {
            boolean hid = (etGhToken.getInputType() & android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0;
            etGhToken.setInputType(hid ? android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            btnGhToggle.setText(hid ? "Hide" : "Show");
        });
        btnGhClear.setOnClickListener(v -> {
            ghVault.putSecret("pat_token", "");
            etGhToken.setText("");
            refresh.run();
            Toast.makeText(this, "GitHub token cleared", Toast.LENGTH_SHORT).show();
        });
        btnGhSave.setOnClickListener(v -> {
            String pat = etGhToken.getText().toString().trim();
            if (pat.isEmpty()) { Toast.makeText(this, "Enter a GitHub PAT", Toast.LENGTH_SHORT).show(); return; }
            ghVault.putSecret("pat_token", pat);
            refresh.run();
            if (gitHubController != null) gitHubController.onTabOpened();
            Toast.makeText(this, "GitHub PAT encrypted & saved", Toast.LENGTH_SHORT).show();
        });
        d.show();
    }

    private void createStarterFileFromPicker(String fileName) {
        if ("App.jsx".equalsIgnoreCase(fileName) || "package.json".equalsIgnoreCase(fileName)) {
            openNovaFullStackStarter(true);
            return;
        }
        try {
            File baseDir = currentProject != null ? new File(currentProject.path) : new File(termuxEnv.getProjectsPath());
            if (!baseDir.exists()) baseDir.mkdirs();
            File target = new File(baseDir, fileName);
            if (!target.exists()) {
                try (FileWriter fw = new FileWriter(target)) {
                    fw.write(TemplateManager.getTemplate(fileName));
                }
            }
            if (explorerAdapter != null) explorerAdapter.rebuildTree();
            loadFile(FSNode.fromFile(target), true);
            switchMainTab(MainTab.EDITOR);
            Toast.makeText(this, "Opened: " + fileName, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadProject(Project project) {
        File dir = new File(project.path);
        binding.tvProjectSubtitle.setText(project.name.toUpperCase());
        explorerAdapter.setRootDirectory(dir);

        // If a file is ALREADY active in editor and exists, do NOT override it!
        if (currentFSNode != null && currentFSNode.getFile() != null && currentFSNode.getFile().exists()) {
            return;
        }

        File[] files = dir.listFiles();
        if (files != null && files.length > 0) {
            for (File f : files) {
                if (f.isFile()) {
                    loadFile(FSNode.fromFile(f), true);
                    break;
                }
            }
        } else {
            File defaultFile = new File(dir, "main.cpp");
            try {
                if (defaultFile.createNewFile()) {
                    try (FileWriter writer = new FileWriter(defaultFile)) {
                        writer.write(TemplateManager.getTemplate("main.cpp"));
                    }
                }
                explorerAdapter.rebuildTree();
                loadFile(FSNode.fromFile(defaultFile), true);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void loadFile(File file) {
        if (file != null) {
            loadFile(FSNode.fromFile(file), true);
        }
    }

    private void loadFile(FSNode node) {
        loadFile(node, true);
    }

    private void loadFile(FSNode node, boolean addTab) {
        if (node == null || node.isDirectory()) return;

        // If clicking/loading the same file that is ALREADY loaded, just ensure tab is active
        if (currentFSNode != null && currentFSNode.getKey().equals(node.getKey())) {
            if (editorTabsAdapter != null) editorTabsAdapter.setActiveNode(node);
            return;
        }

        saveCurrentFile();
        currentFSNode = node;
        currentFile = node.getFile();
        if (currentFile != null) {
            prefs.edit().putString("last_active_file_path", currentFile.getAbsolutePath()).apply();
        }
        binding.tvActiveFile.setText(node.getName());
        binding.tvActiveFile.setVisibility(View.GONE);

        if (addTab && editorTabsAdapter != null) {
            editorTabsAdapter.openTab(node);
            int idx = editorTabsAdapter.getOpenTabs().indexOf(node);
            if (idx != -1) {
                binding.rvEditorTabs.smoothScrollToPosition(idx);
            }
        } else if (editorTabsAdapter != null) {
            editorTabsAdapter.setActiveNode(node);
        }

        if (explorerAdapter != null) {
            explorerAdapter.setActiveFileKey(node.getKey());
        }

        // Update Title for any recognized language
        String name = node.getName() != null ? node.getName().replaceAll("\\s+", "").toLowerCase() : "";
        if (name.endsWith(".rs")) updateAppTitle("Rust");
        else if (name.endsWith(".py")) updateAppTitle("Python");
        else if (name.endsWith(".java")) updateAppTitle("Java");
        else if (name.endsWith(".js") || name.endsWith(".mjs")) updateAppTitle("JavaScript");
        else if (name.endsWith(".ts") || name.endsWith(".tsx") || name.endsWith(".mts")) updateAppTitle("TypeScript");
        else if (name.endsWith(".bun")) updateAppTitle("Bun");
        else if (name.endsWith(".html") || name.endsWith(".htm")) updateAppTitle("HTML");
        else if (name.endsWith(".css")) updateAppTitle("CSS");
        else if (name.endsWith(".json")) updateAppTitle("JSON");
        else if (name.endsWith(".go")) updateAppTitle("Go");
        else if (name.endsWith(".rb")) updateAppTitle("Ruby");
        else if (name.endsWith(".php")) updateAppTitle("PHP");
        else if (name.endsWith(".lua")) updateAppTitle("Lua");
        else if (name.endsWith(".kt")) updateAppTitle("Kotlin");
        else if (name.endsWith(".cs")) updateAppTitle("C#");
        else if (name.endsWith(".dart")) updateAppTitle("Dart");
        else if (name.endsWith(".zig")) updateAppTitle("Zig");
        else if (name.endsWith(".nim")) updateAppTitle("Nim");
        else if (name.endsWith(".cr")) updateAppTitle("Crystal");
        else if (name.endsWith(".pl")) updateAppTitle("Perl");
        else if (name.endsWith(".pro") || name.endsWith(".plg")) updateAppTitle("Prolog");
        else if (name.endsWith(".asm") || name.endsWith(".nasm")) updateAppTitle("NASM");
        else if (name.endsWith(".tcl")) updateAppTitle("Tcl");
        else if (name.endsWith(".ex") || name.endsWith(".exs")) updateAppTitle("Elixir");
        else if (name.endsWith(".erl")) updateAppTitle("Erlang");
        else if (name.endsWith(".groovy") || name.endsWith(".gvy")) updateAppTitle("Groovy");
        else if (name.endsWith(".rkt") || name.endsWith(".scm")) updateAppTitle("Racket");
        else if (name.endsWith(".f90") || name.endsWith(".f95") || name.endsWith(".f03")) updateAppTitle("Fortran");
        else if (name.endsWith(".awk") || name.endsWith(".gawk")) updateAppTitle("AWK");
        else if (name.endsWith(".swift")) updateAppTitle("Swift");
        else if (name.endsWith(".d")) updateAppTitle("D");
        else if (name.endsWith(".scala") || name.endsWith(".sc")) updateAppTitle("Scala");
        else if (name.endsWith(".gleam")) updateAppTitle("Gleam");
        else if (name.endsWith(".vala")) updateAppTitle("Vala");
        else if (name.endsWith(".cob") || name.endsWith(".cbl")) updateAppTitle("COBOL");
        else if (name.endsWith(".guile") || name.endsWith(".ss")) updateAppTitle("Guile");
        else if (name.endsWith(".lisp") || name.endsWith(".lsp") || name.endsWith(".cl")) updateAppTitle("Lisp");
        else if (name.endsWith(".fs") || name.endsWith(".fth") || name.endsWith(".4th")) updateAppTitle("Forth");
        else if (name.endsWith(".ps1")) updateAppTitle("PowerShell");
        else if (name.endsWith(".zsh")) updateAppTitle("Zsh");
        else if (name.endsWith(".fish")) updateAppTitle("Fish");
        else if (name.endsWith(".m") || name.endsWith(".oct")) updateAppTitle("Octave");
        else if (name.endsWith(".sh") || name.endsWith(".bash")) updateAppTitle("Shell");
        else if (name.endsWith(".cpp") || name.endsWith(".cc") || name.endsWith(".cxx")) updateAppTitle("C++");
        else if (name.endsWith(".c") || name.endsWith(".h")) updateAppTitle("C");
        else updateAppTitle(node.getName());

        setupTwoTierBottomBar();

        String content = "";
        try {
            content = node.readContent(this);
        } catch (IOException e) {
            e.printStackTrace();
        }

        isUpdatingText = true;
        binding.codeEditor.setText(content);
        isUpdatingText = false;
        binding.codeEditor.setCurrentLanguage(node.getName());
        SyntaxHighlighter.highlight(binding.codeEditor.getText(), node.getName());
    }

    private void saveCurrentFile() {
        // Never mutate pasted/saved code on save or run; live typing fix is handled per-keystroke in LineNumberEditText.
        if (currentFSNode != null) {
            currentFSNode.writeContent(this, binding.codeEditor.getText().toString());
        } else if (currentFile != null) {
            try (FileWriter writer = new FileWriter(currentFile)) {
                writer.write(binding.codeEditor.getText().toString());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void runCode() {
        if (currentFSNode == null && currentFile == null) {
            Toast.makeText(this, "No file open to run", Toast.LENGTH_SHORT).show();
            return;
        }

        saveCurrentFile();

        String fileName = currentFSNode != null ? currentFSNode.getName() : currentFile.getName();
        File localFile = currentFSNode != null ? currentFSNode.getFile() : currentFile;
        String lowerName = fileName.toLowerCase();

        if (lowerName.endsWith(".sql") || lowerName.contains(".sql")) {
            Toast.makeText(this, "SQL runner is temporarily disabled and will return in a future update.", Toast.LENGTH_LONG).show();
            return;
        }

        File fullStackRoot = findPackageJsonRoot(localFile != null ? localFile.getParentFile() : null);
        if (fullStackRoot != null && (lowerName.endsWith(".jsx") || lowerName.endsWith(".tsx")
                || lowerName.endsWith(".css") || lowerName.equals("package.json")
                || lowerName.equals("vite.config.js") || lowerName.equals("server.js")
                || lowerName.equals("index.html"))) {
            runFullStackProject(fullStackRoot);
            return;
        }
        if (!lowerName.endsWith(".html") && !lowerName.endsWith(".htm")) {
            switchMainTab(MainTab.TERMINAL);
        }

        if (localFile != null && localFile.exists() && localFile.getParentFile() != null) {
            String parentDir = localFile.getParentFile().getAbsolutePath();
            executeInTermux(parentDir, fileName, localFile);
        } else {
            // For cloud/SAF items without direct POSIX path, sync to Termux workspace
            File syncedDir = new File(termuxEnv.getProjectsPath(), "SyncedWorkspace");
            if (!syncedDir.exists()) syncedDir.mkdirs();
            File syncedFile = new File(syncedDir, fileName);
            try (FileWriter fw = new FileWriter(syncedFile)) {
                fw.write(binding.codeEditor.getText().toString());
            } catch (Exception ignored) {}

            // Also copy sibling files (style.css, script.js, images) if available from SAF parent
            if (currentFSNode != null && currentFSNode.getDocFile() != null && currentFSNode.getDocFile().getParentFile() != null) {
                DocumentFile parentDoc = currentFSNode.getDocFile().getParentFile();
                if (parentDoc != null && parentDoc.isDirectory()) {
                    for (DocumentFile sibling : parentDoc.listFiles()) {
                        if (sibling.isFile() && sibling.getName() != null && !sibling.getName().equals(fileName)) {
                            File destSibling = new File(syncedDir, sibling.getName());
                            try (InputStream in = getContentResolver().openInputStream(sibling.getUri());
                                 OutputStream out = new java.io.FileOutputStream(destSibling)) {
                                byte[] buf = new byte[4096];
                                int len;
                                while ((len = in.read(buf)) != -1) {
                                    out.write(buf, 0, len);
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }

            executeInTermux(syncedDir.getAbsolutePath(), fileName, syncedFile);
        }
    }

    private String getMissingToolchainPackage(String langName, String fileName) {
        String libKey = getLibraryKey(langName, fileName);
        if (libKey == null || libKey.equals("html") || libKey.equals("shell") || libKey.equals("sql")) {
            return null;
        }
        if (("kotlin".equals(libKey) || "groovy".equals(libKey) || "scala".equals(libKey))
                && !com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, "java")) {
            return "java";
        }
        if (("crystal".equals(libKey) || "nim".equals(libKey) || "valac".equals(libKey) || "ldc".equals(libKey))
                && !com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, "c_cpp")) {
            return "c_cpp";
        }
        if ("gnucobol".equals(libKey)
                && !new File(getFilesDir(), "usr/lib/libgmp.so").exists()
                && !com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, "gawk")) {
            return "gawk";
        }
        if (("guile".equals(libKey) || "zsh".equals(libKey))
                && !new File(getFilesDir(), "usr/lib/libandroid-support.so").exists()
                && !com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, "python")) {
            return "python";
        }
        if ("octave".equals(libKey)
                && !new File(getFilesDir(), "usr/lib/libpcre2-8.so").exists()
                && !com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, "prolog")) {
            return "prolog";
        }
        if (!com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, libKey)) {
            return libKey;
        }
        return null;
    }

    private String getToolchainDisplayName(String langName, String fileName) {
        String libKey = getLibraryKey(langName, fileName);
        String name = com.rajkumar.codereditor.terminal.ToolchainInstaller.getDisplayName(libKey);
        return !"Unknown package".equals(name) ? name : (langName + " Toolchain");
    }

    private String getLibraryKey(String langName, String fileName) {
        String lower = fileName != null ? fileName.toLowerCase() : "";
        if ("C++".equalsIgnoreCase(langName) || "C".equalsIgnoreCase(langName)) return "c_cpp";
        if ("Java".equalsIgnoreCase(langName)) return "java";
        if ("Python".equalsIgnoreCase(langName)) return "python";
        if (lower.endsWith(".ts") || lower.endsWith(".tsx") || lower.endsWith(".mts") || "Deno".equalsIgnoreCase(langName)) return "deno";
        if (lower.endsWith(".bun") || "Bun".equalsIgnoreCase(langName)) return "bun";
        if ("JavaScript".equalsIgnoreCase(langName) || "Node.js".equalsIgnoreCase(langName) || lower.endsWith(".js") || lower.endsWith(".mjs")) return "nodejs";
        if ("Go".equalsIgnoreCase(langName)) return "go";
        if ("Rust".equalsIgnoreCase(langName)) return "rust";
        if ("Kotlin".equalsIgnoreCase(langName)) return "kotlin";
        if ("C#".equalsIgnoreCase(langName)) return "csharp";
        if ("PHP".equalsIgnoreCase(langName)) return "php";
        if ("Ruby".equalsIgnoreCase(langName)) return "ruby";
        if ("Lua".equalsIgnoreCase(langName)) return "lua";
        if ("Perl".equalsIgnoreCase(langName)) return "perl";
        if ("Dart".equalsIgnoreCase(langName)) return "dart";
        if ("Zig".equalsIgnoreCase(langName)) return "zig";
        if ("Prolog".equalsIgnoreCase(langName)) return "prolog";
        if ("NASM".equalsIgnoreCase(langName)) return "nasm";
        if ("Tcl".equalsIgnoreCase(langName)) return "tcl";
        if ("Elixir".equalsIgnoreCase(langName) || "Erlang".equalsIgnoreCase(langName)) return "elixir";
        if ("Groovy".equalsIgnoreCase(langName)) return "groovy";
        if ("Racket".equalsIgnoreCase(langName)) return "racket";
        if ("Nim".equalsIgnoreCase(langName)) return "nim";
        if ("Crystal".equalsIgnoreCase(langName)) return "crystal";
        if ("Fortran".equalsIgnoreCase(langName)) return "fortran";
        if ("AWK".equalsIgnoreCase(langName)) return "gawk";
        if ("Swift".equalsIgnoreCase(langName)) return "swift";
        if ("D".equalsIgnoreCase(langName) || "LDC".equalsIgnoreCase(langName)) return "ldc";
        if ("Scala".equalsIgnoreCase(langName)) return "scala";
        if ("Gleam".equalsIgnoreCase(langName)) return "gleam";
        if ("Vala".equalsIgnoreCase(langName)) return "valac";
        if ("COBOL".equalsIgnoreCase(langName)) return "gnucobol";
        if ("Guile".equalsIgnoreCase(langName)) return "guile";
        if ("Lisp".equalsIgnoreCase(langName) || "SBCL".equalsIgnoreCase(langName)) return "sbcl";
        if ("Forth".equalsIgnoreCase(langName) || "Gforth".equalsIgnoreCase(langName)) return "gforth";
        if ("PowerShell".equalsIgnoreCase(langName)) return "powershell";
        if ("Zsh".equalsIgnoreCase(langName)) return "zsh";
        if ("Fish".equalsIgnoreCase(langName)) return "fish";
        if ("Octave".equalsIgnoreCase(langName)) return "octave";
        return langName != null ? langName.toLowerCase() : "c_cpp";
    }

    private void executeInTermux(String workingDir, String fileName, File localFile) {
        if (!runManager.isSupportedFile(fileName)) {
            binding.terminalView.appendOutput("\n\u001B[33m⚠️ Unknown or missing file extension: '" + fileName + "'\u001B[0m\n");
            binding.terminalView.appendOutput("\u001B[36m💡 Tip: Use 3-Dot Menu -> 'Languages & File Names' (e.g. app.ex for Elixir, main.rkt for Racket, Main.dart for Dart).\u001B[0m\n");
            return;
        }
        LanguageRunner runner = runManager.getRunnerForFile(fileName);
        String baseName = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        String pathHash = Integer.toHexString((workingDir + "/" + fileName).hashCode());
        String binDir = "$HOME/.bin_cache";
        String outputBinary = binDir + "/" + baseName + "_" + pathHash + ".out";
        String langName = runner.getLanguageName();

        // 0. Auto-clean expired binary artifacts (>24h)
        com.rajkumar.codereditor.util.BinaryCacheManager.cleanupExpiredBinaries(this);

        // 1. Special handling for HTML / Web Server & Live In-App Preview
        String lowerFile = fileName != null ? fileName.trim().toLowerCase(java.util.Locale.US) : "";
        if ("HTML".equalsIgnoreCase(langName) || lowerFile.endsWith(".html") || lowerFile.endsWith(".htm")) {
            handleHtmlExecution(workingDir, fileName, localFile);
            return;
        }

        // 2. Check if required compiler/runtime is installed; if missing, install from TermCode GitHub Releases CDN
        String missingPkg = getMissingToolchainPackage(langName, fileName);
        if (missingPkg != null) {
            termuxEnv.clearAptLocks();
            String pkgDisplayName = com.rajkumar.codereditor.terminal.ToolchainInstaller.getDisplayName(missingPkg);
            String toolName = !"Unknown package".equals(pkgDisplayName) ? pkgDisplayName : getToolchainDisplayName(langName, fileName);
            binding.terminalView.appendOutput("\n\u001B[33m⚠️ " + toolName + " is required and not installed yet!\u001B[0m\n");
            showToolchainInstallDialog(missingPkg, () -> {
                executeInTermux(workingDir, fileName, localFile);
            });
            return;
        }

        String runFile = fileName;
        String runOutput = outputBinary;

        // 4. Smart Java class name synchronization via build cache (prevents duplicate files in workspace)
        if ("Java".equalsIgnoreCase(langName)) {
            String editorText = binding.codeEditor.getText().toString();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("public\\s+class\\s+([A-Za-z0-9_]+)").matcher(editorText);
            if (m.find()) {
                String publicClass = m.group(1);
                String expectedName = publicClass + ".java";
                if (!fileName.equals(expectedName)) {
                    try {
                        File binCacheDir = com.rajkumar.codereditor.util.BinaryCacheManager.getBinaryCacheDir(this);
                        File properFile = new File(binCacheDir, expectedName);
                        java.nio.file.Files.write(properFile.toPath(), editorText.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        runFile = binDir + "/" + expectedName;
                        runOutput = binDir + "/" + publicClass + ".out";
                    } catch (Exception ignored) {}
                } else {
                    runOutput = binDir + "/" + publicClass + ".out";
                }
            } else {
                java.util.regex.Matcher mClass = java.util.regex.Pattern.compile("class\\s+([A-Za-z0-9_]+)").matcher(editorText);
                if (mClass.find()) {
                    String className = mClass.group(1);
                    runOutput = binDir + "/" + className + ".out";
                }
            }
        }

        // 5. Toolchain verified -> Compile and Execute directly
        StringBuilder cmd = new StringBuilder();
        if (runner.getCompileCommand(runFile, runOutput) != null) {
            cmd.append(runner.getCompileCommand(runFile, runOutput))
                    .append(" && ")
                    .append(runner.getRunCommand(runOutput));
        } else {
            cmd.append(runner.getRunCommand(runFile));
        }

        binding.terminalView.appendOutput("\u001B[36m⚙️ Compiling & Executing " + runFile + "...\u001B[0m\n");
        binding.terminalView.appendOutput("\u001B[32m$ " + cmd.toString() + "\u001B[0m\n");
        runTerminalCommand(cmd.toString(), workingDir);

        // Rebuild file tree after compilation (binary files like .out/.class are filtered out)
        binding.terminalView.postDelayed(() -> {
            if (explorerAdapter != null) {
                explorerAdapter.rebuildTree();
            }
        }, 1500);
    }

    private void openNovaFullStackStarter(boolean showToast) {
        File starterDir = new File(termuxEnv.getProjectsPath(), "NovaFullStack");
        copyAssetFolderIfMissing("fullstack-starter", starterDir);
        File appJsx = new File(starterDir, "src/App.jsx");
        File serverJs = new File(starterDir, "server.js");
        File openTarget = appJsx.exists() ? appJsx : (serverJs.exists() ? serverJs : new File(starterDir, "package.json"));

        currentProject = new Project("NovaFullStack", "Full-Stack", starterDir.getAbsolutePath());
        binding.tvProjectSubtitle.setText("NOVAFULLSTACK");
        binding.tabExplorer.tvExpTabSubtitle.setText("NOVAFULLSTACK");
        explorerAdapter.clearExternalFolders();
        explorerAdapter.setRootDirectory(starterDir);
        if (editorTabsAdapter != null) {
            editorTabsAdapter.clearTabs();
        }
        if (serverJs.exists() && !serverJs.equals(openTarget)) {
            loadFile(FSNode.fromFile(serverJs), false);
        }
        if (openTarget.exists()) {
            loadFile(FSNode.fromFile(openTarget), true);
        }
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
        if (showToast) {
            Toast.makeText(this, "Opened Full-Stack Starter (React + Express)", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyAssetFolderIfMissing(String assetPath, File destDir) {
        try {
            if (!destDir.exists()) destDir.mkdirs();
            String[] children = getAssets().list(assetPath);
            if (children == null || children.length == 0) return;
            for (String child : children) {
                String childAsset = assetPath + "/" + child;
                File destChild = new File(destDir, child);
                String[] sub = getAssets().list(childAsset);
                if (sub != null && sub.length > 0) {
                    copyAssetFolderIfMissing(childAsset, destChild);
                } else if (!destChild.exists()) {
                    try (InputStream in = getAssets().open(childAsset);
                         OutputStream out = new java.io.FileOutputStream(destChild)) {
                        byte[] buf = new byte[4096];
                        int len;
                        while ((len = in.read(buf)) != -1) {
                            out.write(buf, 0, len);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private File findPackageJsonRoot(File startDir) {
        File dir = startDir;
        for (int i = 0; i < 4 && dir != null; i++) {
            if (new File(dir, "package.json").exists()) {
                return dir;
            }
            dir = dir.getParentFile();
        }
        return null;
    }

    private void runFullStackProject(File projectRoot) {
        if (projectRoot == null || !projectRoot.exists()) return;
        saveCurrentFile();

        if (!com.rajkumar.codereditor.terminal.ToolchainInstaller.isToolchainInstalled(this, "nodejs")) {
            termuxEnv.clearAptLocks();
            binding.terminalView.appendOutput("\n\u001B[33m⚠️ Node.js & NPM is required to run Full-Stack projects!\u001B[0m\n");
            showToolchainInstallDialog("nodejs", () -> runFullStackProject(projectRoot));
            return;
        }

        if (DevServerForegroundService.isBackendRunning()) {
            int livePort = DevServerForegroundService.getActivePort();
            showWebPreviewDialog(projectRoot.getAbsolutePath(), "", null, livePort > 0 ? livePort : 3000);
            return;
        }

        switchMainTab(MainTab.TERMINAL);
        final boolean[] previewOpened = {false};
        final java.util.regex.Pattern vitePortPattern = java.util.regex.Pattern.compile("http://(?:127\\.0\\.0\\.1|localhost):(\\d+)");
        DevServerForegroundService.setBackendOutputListener(line -> runOnUiThread(() -> {
            binding.terminalView.appendOutput(line);
            if (!previewOpened[0] && line != null && (line.contains("Local:") || line.contains("VITE"))) {
                java.util.regex.Matcher m = vitePortPattern.matcher(line);
                if (m.find()) {
                    try {
                        int detectedPort = Integer.parseInt(m.group(1));
                        if (detectedPort != 5000) {
                            previewOpened[0] = true;
                            binding.terminalView.postDelayed(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    showWebPreviewDialog(projectRoot.getAbsolutePath(), "", null, detectedPort);
                                }
                            }, 250);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }));

        File frontendDir = null;
        File backendDir = null;
        String rootName = projectRoot.getName().toLowerCase();
        if ("frontend".equals(rootName) || "client".equals(rootName)) {
            frontendDir = projectRoot;
            File p = projectRoot.getParentFile();
            if (p != null) {
                for (String b : new String[]{"backend", "server"}) {
                    File cand = new File(p, b);
                    if (new File(cand, "package.json").exists() || new File(cand, "server.js").exists() || new File(cand, "index.js").exists()) {
                        backendDir = cand;
                        break;
                    }
                }
            }
        } else if ("backend".equals(rootName) || "server".equals(rootName)) {
            backendDir = projectRoot;
            File p = projectRoot.getParentFile();
            if (p != null) {
                for (String f : new String[]{"frontend", "client"}) {
                    File cand = new File(p, f);
                    if (new File(cand, "package.json").exists()) {
                        frontendDir = cand;
                        break;
                    }
                }
            }
        } else {
            for (String f : new String[]{"frontend", "client"}) {
                File cand = new File(projectRoot, f);
                if (new File(cand, "package.json").exists()) { frontendDir = cand; break; }
            }
            for (String b : new String[]{"backend", "server"}) {
                File cand = new File(projectRoot, b);
                if (new File(cand, "package.json").exists() || new File(cand, "server.js").exists() || new File(cand, "index.js").exists()) {
                    backendDir = cand;
                    break;
                }
            }
        }

        boolean isDualFolder = (frontendDir != null && backendDir != null);
        File hybridBackendEntry = null;
        if (!isDualFolder && new File(projectRoot, "package.json").exists()) {
            for (String rel : new String[]{"backend/server.js", "backend/index.js", "server/server.js", "server/index.js"}) {
                File cand = new File(projectRoot, rel);
                if (cand.exists()) {
                    hybridBackendEntry = cand;
                    break;
                }
            }
        }

        // Deep-scan the entire Full-Stack project for desktop-only binaries/addons incompatible with Android.
        binding.terminalView.appendOutput("\n\u001B[36m🔍 Deep-scanning project files for mobile compatibility...\u001B[0m\n");
        com.rajkumar.codereditor.runner.FullStackCompatibilityHelper.ScanReport compatReport =
                com.rajkumar.codereditor.runner.FullStackCompatibilityHelper.deepScanProject(projectRoot, frontendDir, backendDir);
        if (!compatReport.isCompatible()) {
            binding.terminalView.appendOutput("\u001B[31m❌ Not Compatible for Mobile — Laptop / Desktop Required\u001B[0m\n");
            binding.terminalView.appendOutput("\u001B[37m   Scanned: " + compatReport.filesScanned + " files · Stack: " + compatReport.detectedStack + "\u001B[0m\n");
            StringBuilder dialogMsg = new StringBuilder();
            dialogMsg.append("Scanned ").append(compatReport.filesScanned)
                    .append(" project files (").append(compatReport.detectedStack).append(").\n\n")
                    .append("This project is NOT officially supported on Android mobile and must be run on a Laptop/Desktop because of:\n\n");
            int shown = 0;
            for (com.rajkumar.codereditor.runner.FullStackCompatibilityHelper.Issue issue : compatReport.issues) {
                String loc = issue.filePath + " (Line " + issue.lineNumber + ")";
                binding.terminalView.appendOutput("  \u001B[31m• [" + issue.category + "] " + issue.item + "\u001B[0m -> " + loc + "\n");
                if (issue.matchedSnippet != null && !issue.matchedSnippet.isEmpty()) {
                    binding.terminalView.appendOutput("    \u001B[37mDetected:\u001B[0m " + issue.matchedSnippet + "\n");
                }
                binding.terminalView.appendOutput("    \u001B[33mReason:\u001B[0m " + issue.reason + "\n");
                if (shown < 6) {
                    dialogMsg.append("• ").append(issue.item).append(" — ").append(loc).append("\n");
                    if (issue.matchedSnippet != null && !issue.matchedSnippet.isEmpty()) {
                        dialogMsg.append("  Code: ").append(issue.matchedSnippet).append("\n");
                    }
                    dialogMsg.append("  Reason: ").append(issue.reason).append("\n\n");
                    shown++;
                }
            }
            if (compatReport.issues.size() > 6) {
                dialogMsg.append("...and ").append(compatReport.issues.size() - 6).append(" more (see Terminal for full report).\n\n");
            }
            dialogMsg.append("Supported on Mobile: Pure-JS React, Vite, Express.js, Mongoose, Supabase, and Tailwind CSS.");
            binding.terminalView.appendOutput("\u001B[36mℹ️ Verdict: Officially supported on Laptop/Desktop only (unless desktop-only packages are replaced with pure-JS alternatives).\u001B[0m\n");
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Desktop-Only Project Detected")
                    .setMessage(dialogMsg.toString())
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        binding.terminalView.appendOutput("\u001B[32m✅ Compatibility Scan Passed (" + compatReport.filesScanned + " files · " + compatReport.detectedStack + ")\u001B[0m\n");

        String npmEnv = "mkdir -p \"$HOME/.bin_cache/npm\" \"$HOME/.bin_cache/tmp\" && export npm_config_cache=\"$HOME/.bin_cache/npm\" npm_config_update_notifier=false; if [ -f \"$PREFIX/etc/tls/cert.pem\" ]; then export SSL_CERT_FILE=\"$PREFIX/etc/tls/cert.pem\" NODE_EXTRA_CA_CERTS=\"$PREFIX/etc/tls/cert.pem\"; fi; ";
        String fullCmd;
        boolean needsInstall = false;

        if (isDualFolder) {
            boolean beInstall = new File(backendDir, "package.json").exists() && !hasValidNodeModules(backendDir);
            boolean feInstall = !hasValidNodeModules(frontendDir);
            needsInstall = beInstall || feInstall;

            String beCmd = resolveNodeStartCmd(backendDir);
            String feCmd = resolveNodeStartCmd(frontendDir);
            StringBuilder dual = new StringBuilder(npmEnv);
            if (beInstall) {
                dual.append("(cd \"").append(backendDir.getAbsolutePath()).append("\" && echo '[Backend] Installing packages...' && npm install --no-audit --no-fund) && ");
            }
            if (feInstall) {
                dual.append("(cd \"").append(frontendDir.getAbsolutePath()).append("\" && echo '[Frontend] Installing packages...' && npm install --no-audit --no-fund) && ");
            }
            dual.append("(cd \"").append(backendDir.getAbsolutePath()).append("\" && chmod -R 755 node_modules/.bin 2>/dev/null; ").append(beCmd).append(" 2>&1 | sed 's/^/[Backend] /') & ");
            dual.append("(cd \"").append(frontendDir.getAbsolutePath()).append("\" && chmod -R 755 node_modules/.bin 2>/dev/null; ").append(feCmd).append(" 2>&1 | sed 's/^/[Frontend] /') & wait");
            fullCmd = dual.toString();
            binding.terminalView.appendOutput("\n\u001B[36m🚀 Starting Dual Full-Stack (Backend: " + backendDir.getName() + " + Frontend: " + frontendDir.getName() + ")...\u001B[0m\n");
        } else {
            String pkgJson = readTextSafe(new File(projectRoot, "package.json"));
            needsInstall = !hasValidNodeModules(projectRoot);
            String startCmd = resolveNodeStartCmd(projectRoot);
            if (pkgJson.contains("\"concurrently \\\"node server.js\\\"")) {
                try {
                    String fixedPkg = pkgJson.replace(
                            "\"dev\": \"concurrently \\\"node server.js\\\" \\\"vite --port 3000 --host 127.0.0.1\\\"\"",
                            "\"dev\": \"node ./node_modules/concurrently/dist/bin/concurrently.js \\\"node server.js\\\" \\\"node ./node_modules/vite/bin/vite.js --port 3000 --host 127.0.0.1\\\"\""
                    );
                    java.nio.file.Files.write(new File(projectRoot, "package.json").toPath(),
                            fixedPkg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } catch (Exception ignored) {}
            }
            String installPrefix = needsInstall ? "npm install --no-audit --no-fund && " : "";
            if (hybridBackendEntry != null) {
                String relBackend = projectRoot.toURI().relativize(hybridBackendEntry.toURI()).getPath();
                String combinedStart = "(node \"" + relBackend + "\" 2>&1 | sed 's/^/[Backend] /') & (" + startCmd + " 2>&1 | sed 's/^/[Frontend] /') & wait";
                fullCmd = npmEnv + installPrefix + "(chmod -R 755 node_modules/.bin 2>/dev/null || true) && " + combinedStart;
                binding.terminalView.appendOutput("\n\u001B[36m🚀 Starting Hybrid Full-Stack (" + projectRoot.getName() + " + " + relBackend + ")...\u001B[0m\n");
            } else {
                fullCmd = npmEnv + installPrefix + "(chmod -R 755 node_modules/.bin 2>/dev/null || true) && " + startCmd;
                binding.terminalView.appendOutput("\n\u001B[36m🚀 Starting Full-Stack Project (" + projectRoot.getName() + ")...\u001B[0m\n");
            }
        }

        binding.terminalView.appendOutput("\u001B[32m$ " + fullCmd + "\u001B[0m\n");
        if (needsInstall) {
            binding.terminalView.appendOutput("\u001B[33m📦 Step 1/2: Installing npm packages from registry.npmjs.org...\u001B[0m\n");
        }

        File launchDir = isDualFolder ? (projectRoot.getParentFile() != null && projectRoot.equals(frontendDir) ? projectRoot.getParentFile() : projectRoot) : projectRoot;
        DevServerForegroundService.startBackendServer(this, fullCmd, launchDir.getAbsolutePath(), 3000);
        waitForPortAndOpenPreview(frontendDir != null ? frontendDir : projectRoot, new int[]{3000, 3001, 5173}, needsInstall ? 150000L : 45000L, previewOpened);
    }

    private boolean hasValidNodeModules(File dir) {
        String pkgJson = readTextSafe(new File(dir, "package.json"));
        File effectiveNm = termuxEnv.getEffectiveNodeModulesDir(dir);
        boolean ok = new File(effectiveNm, ".package-lock.json").exists()
                || (!pkgJson.contains("\"vite\"") && effectiveNm.exists() && effectiveNm.list() != null && effectiveNm.list().length > 0);
        if (pkgJson.contains("\"vite\"") && !new File(effectiveNm, "vite/bin/vite.js").exists()) ok = false;
        if (pkgJson.contains("\"express\"") && !new File(effectiveNm, "express").exists()) ok = false;
        return ok;
    }

    private String resolveNodeStartCmd(File dir) {
        String pkgJson = readTextSafe(new File(dir, "package.json"));
        return com.rajkumar.codereditor.runner.FullStackCompatibilityHelper.resolveSafeStartCommand(dir, pkgJson);
    }

    private String readTextSafe(File file) {
        try {
            if (file != null && file.exists()) {
                return new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void waitForPortAndOpenPreview(File projectRoot, int[] ports, long timeoutMs, boolean[] previewOpened) {
        new Thread(() -> {
            try { Thread.sleep(1100); } catch (InterruptedException ignored) { return; }
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline && !previewOpened[0] && !isFinishing() && !isDestroyed()) {
                for (int p : ports) {
                    try (java.net.Socket s = new java.net.Socket()) {
                        s.connect(new java.net.InetSocketAddress("127.0.0.1", p), 250);
                        if (!previewOpened[0]) {
                            previewOpened[0] = true;
                            runOnUiThread(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    showWebPreviewDialog(projectRoot.getAbsolutePath(), "", null, p);
                                }
                            });
                        }
                        return;
                    } catch (Exception ignored) {}
                }
                if (!DevServerForegroundService.isBackendRunning()) {
                    try { Thread.sleep(800); } catch (InterruptedException ignored) { break; }
                    if (!DevServerForegroundService.isBackendRunning()) break;
                }
                try { Thread.sleep(700); } catch (InterruptedException ignored) { break; }
            }
        }).start();
    }

    private void handleHtmlExecution(String workingDir, String fileName, File localFile) {
        int port = DevServerForegroundService.ensureStaticServerRunning(this, new File(workingDir), 8080);
        if (port <= 0) port = 8080;

        String cleanName = fileName != null ? fileName.trim() : "index.html";
        String targetUrl = "http://localhost:" + port + "/" + cleanName;
        binding.terminalView.appendOutput("\n\u001B[32m🌐 Persistent Localhost Server Live: " + targetUrl + "\u001B[0m\n");

        // Open clean Web Sandbox Preview directly (Browser tab removed)
        showWebPreviewDialog(workingDir, cleanName, localFile, port);
    }

    private void showWebPreviewDialog(String workingDir, String fileName, File localFile) {
        showWebPreviewDialog(workingDir, fileName, localFile, 8080);
    }

    private void showWebPreviewDialog(String workingDir, String fileName, File localFile, int port) {
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar);
        dialog.setContentView(R.layout.dialog_web_preview);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            dialog.getWindow().setStatusBarColor(Color.parseColor("#21252B"));
            dialog.getWindow().setNavigationBarColor(Color.parseColor("#21252B"));
            View decor = dialog.getWindow().getDecorView();
            ViewCompat.setOnApplyWindowInsetsListener(decor, (v, insets) -> {
                Insets sb = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
                Insets nb = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                v.setPadding(sb.left, sb.top, sb.right, Math.max(nb.bottom, ime.bottom));
                return insets;
            });
        }

        TextView tvUrl = dialog.findViewById(R.id.tvPreviewUrl);
        TextView tvVpPill = dialog.findViewById(R.id.tvSandboxVpPill);
        ImageButton btnExtBrowser = dialog.findViewById(R.id.btnOpenExternalBrowser);
        ImageButton btnClose = dialog.findViewById(R.id.btnClosePreview);
        ProgressBar progressWeb = dialog.findViewById(R.id.progressWeb);
        WebView webView = dialog.findViewById(R.id.webViewPreview);

        View consoleDrawer = dialog.findViewById(R.id.sandboxConsoleDrawer);
        TextView tvConsoleBody = dialog.findViewById(R.id.tvSandboxConsoleBody);
        android.widget.ScrollView svConsole = dialog.findViewById(R.id.svSandboxConsole);
        EditText etEval = dialog.findViewById(R.id.etSandboxEval);
        TextView btnClearConsole = dialog.findViewById(R.id.btnClearSandboxConsole);
        TextView btnCloseConsole = dialog.findViewById(R.id.btnCloseSandboxConsole);

        TextView btnRefresh = dialog.findViewById(R.id.btnRefreshPreview);
        TextView btnConsole = dialog.findViewById(R.id.btnSandboxConsole);
        TextView btnViewport = dialog.findViewById(R.id.btnSandboxViewport);
        TextView btnSource = dialog.findViewById(R.id.btnSandboxSource);
        TextView btnEditor = dialog.findViewById(R.id.btnSandboxEditor);

        String targetUrl = "http://localhost:" + port + "/" + fileName;
        tvUrl.setText(targetUrl);
        tvConsoleBody.setText("Serving workspace at " + targetUrl);

        final int[] logCount = {0};
        final boolean[] isDesktopMode = {false};

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressWeb.setVisibility(View.VISIBLE);
                    progressWeb.setProgress(newProgress);
                } else {
                    progressWeb.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage cm) {
                logCount[0]++;
                btnConsole.setText(">_ Console (" + logCount[0] + ")");
                String msg = cm.message();
                String prefix = "> ";
                int color = Color.parseColor("#98C379");
                if (cm.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR || msg.startsWith("[JS ERR]") || msg.startsWith("[API ERR]")) {
                    prefix = "✖ ";
                    color = Color.parseColor("#F87171");
                } else if (cm.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.WARNING) {
                    prefix = "⚠ ";
                    color = Color.parseColor("#E5C07B");
                } else if (msg.startsWith("[API]") || msg.startsWith("[XHR]")) {
                    prefix = "⇄ ";
                    color = Color.parseColor("#38BDF8");
                }
                android.text.SpannableString ss = new android.text.SpannableString("\n" + prefix + msg);
                ss.setSpan(new android.text.style.ForegroundColorSpan(color), 0, ss.length(), android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                tvConsoleBody.append(ss);
                svConsole.post(() -> svConsole.fullScroll(View.FOCUS_DOWN));
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                String hookJs = "(function(){if(window.__ceHooked)return;window.__ceHooked=true;"
                        + "window.addEventListener('error',function(e){console.error('[JS ERR] '+e.message+' ('+(e.lineno||0)+':'+(e.colno||0)+')');});"
                        + "window.addEventListener('unhandledrejection',function(e){console.error('[JS ERR] Promise: '+(e.reason&&e.reason.message?e.reason.message:e.reason));});"
                        + "var origFetch=window.fetch;if(origFetch){window.fetch=function(u,o){var m=(o&&o.method)||'GET';var t=Date.now();return origFetch.apply(this,arguments).then(function(r){var msg='[API] '+m+' '+u+' -> '+r.status+' ('+(Date.now()-t)+'ms)';if(!r.ok)console.error(msg);else console.log(msg);return r;}).catch(function(err){console.error('[API ERR] '+m+' '+u+' -> '+(err&&err.message?err.message:err));throw err;});};}"
                        + "var origOpen=XMLHttpRequest.prototype.open;var origSend=XMLHttpRequest.prototype.send;"
                        + "XMLHttpRequest.prototype.open=function(m,u){this.__ceM=m;this.__ceU=u;return origOpen.apply(this,arguments);};"
                        + "XMLHttpRequest.prototype.send=function(){var x=this;x.addEventListener('loadend',function(){var msg='[XHR] '+(x.__ceM||'GET')+' '+(x.__ceU||'')+' -> '+x.status;if(x.status===0||x.status>=400)console.error(msg);else console.log(msg);});return origSend.apply(this,arguments);};"
                        + "})();";
                view.evaluateJavascript(hookJs, null);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    loadLocalHtmlDirectly(webView, workingDir, fileName, localFile);
                }
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (failingUrl != null && failingUrl.equals(targetUrl)) {
                    loadLocalHtmlDirectly(webView, workingDir, fileName, localFile);
                }
            }
        });

        webView.loadUrl(targetUrl);

        btnExtBrowser.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)));
            } catch (Exception e) {
                Toast.makeText(this, "No external browser found", Toast.LENGTH_SHORT).show();
            }
        });

        btnRefresh.setOnClickListener(v -> {
            webView.reload();
            Toast.makeText(this, "Reloaded", Toast.LENGTH_SHORT).show();
        });

        btnConsole.setOnClickListener(v -> {
            boolean show = consoleDrawer.getVisibility() != View.VISIBLE;
            consoleDrawer.setVisibility(show ? View.VISIBLE : View.GONE);
        });

        btnClearConsole.setOnClickListener(v -> {
            logCount[0] = 0;
            btnConsole.setText(">_ Console");
            tvConsoleBody.setText("Console cleared.");
        });

        if (btnCloseConsole != null) {
            btnCloseConsole.setOnClickListener(v -> consoleDrawer.setVisibility(View.GONE));
        }

        etEval.setOnEditorActionListener((v, actionId, event) -> {
            String js = etEval.getText().toString().trim();
            if (!js.isEmpty()) {
                etEval.setText("");
                webView.evaluateJavascript(js, res -> {
                    logCount[0]++;
                    btnConsole.setText(">_ Console (" + logCount[0] + ")");
                    tvConsoleBody.append("\n> " + js + "\n< " + res);
                    svConsole.post(() -> svConsole.fullScroll(View.FOCUS_DOWN));
                });
            }
            return true;
        });

        btnViewport.setOnClickListener(v -> {
            isDesktopMode[0] = !isDesktopMode[0];
            if (isDesktopMode[0]) {
                tvVpPill.setText("Desktop");
                btnViewport.setText("📱 Mobile");
                settings.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36");
                webView.setInitialScale(65);
            } else {
                tvVpPill.setText("Mobile");
                btnViewport.setText("🖥 Desktop");
                settings.setUserAgentString(null);
                webView.setInitialScale(0);
            }
            webView.reload();
        });

        btnSource.setOnClickListener(v -> {
            String src = binding.codeEditor.getText() != null ? binding.codeEditor.getText().toString() : "";
            String displaySrc = src.length() > 30000 ? src.substring(0, 30000) + "\n\n... [truncated for preview]" : src;
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            TextView tvSrc = new TextView(this);
            tvSrc.setText(displaySrc);
            tvSrc.setTypeface(android.graphics.Typeface.MONOSPACE);
            tvSrc.setTextSize(11.5f);
            tvSrc.setTextColor(Color.parseColor("#E6EDF3"));
            tvSrc.setPadding(32, 24, 32, 24);
            tvSrc.setTextIsSelectable(true);
            sv.setBackgroundColor(Color.parseColor("#16181E"));
            sv.addView(tvSrc);
            new AlertDialog.Builder(this)
                    .setTitle("Source (" + fileName + ")")
                    .setView(sv)
                    .setPositiveButton("Close", null)
                    .show();
        });

        btnEditor.setOnClickListener(v -> dialog.dismiss());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> {
            try {
                webView.stopLoading();
                webView.loadUrl("about:blank");
                if (webView.getParent() instanceof ViewGroup) {
                    ((ViewGroup) webView.getParent()).removeView(webView);
                }
                webView.removeAllViews();
                webView.destroy();
            } catch (Exception ignored) {}
        });

        dialog.show();
    }

    private void loadHtmlPreview(WebView webView, String workingDir, String fileName, File localFile, String targetUrl) {
        if (localFile != null && localFile.exists()) {
            webView.loadUrl("file://" + localFile.getAbsolutePath());
        } else {
            String editorContent = binding.codeEditor.getText().toString();
            webView.loadDataWithBaseURL("file://" + workingDir + "/", editorContent, "text/html", "UTF-8", null);
        }
    }

    private void loadLocalHtmlDirectly(WebView webView, String workingDir, String fileName, File localFile) {
        if (localFile != null && localFile.exists()) {
            webView.loadUrl("file://" + localFile.getAbsolutePath());
        } else {
            String editorContent = binding.codeEditor.getText().toString();
            webView.loadDataWithBaseURL("file://" + workingDir + "/", editorContent, "text/html", "UTF-8", null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveCurrentFile();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        saveCurrentFile();
        if (autoCompleteManager != null) {
            autoCompleteManager.dismiss();
        }
        if (terminalSession != null) {
            terminalSession.stop();
        }
        DevServerForegroundService.stopAll(this);
    }

    @Override
    public void onBackPressed() {
        if (autoCompleteManager != null && autoCompleteManager.isShowing()) {
            autoCompleteManager.dismiss();
        } else if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else if (currentMainTab == MainTab.BROWSER && proBrowserController != null && proBrowserController.handleBackPressed()) {
            // navigated back inside browser
        } else if (currentMainTab != MainTab.EDITOR) {
            switchMainTab(MainTab.EDITOR);
        } else {
            super.onBackPressed();
        }
    }
}
