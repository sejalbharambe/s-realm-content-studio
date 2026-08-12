package com.srealm.contentstudio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "subtitle_style_settings")
public class SubtitleStyleSettings {
  public static final String DEFAULT_FONT = "Arial";
  public static final int DEFAULT_SIZE = 48;

  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", nullable = false, unique = true)
  private VideoProject project;

  @Column(name = "font_family", nullable = false)
  private String fontFamily = DEFAULT_FONT;
  @Column(name = "font_size", nullable = false)
  private int fontSize = DEFAULT_SIZE;
  @Column(name = "text_color", nullable = false, length = 7)
  private String textColor = "#FFFFFF";
  @Column(name = "outline_color", nullable = false, length = 7)
  private String outlineColor = "#000000";
  @Column(name = "outline_width", nullable = false)
  private double outlineWidth = 2d;
  @Enumerated(EnumType.STRING)
  @Column(name = "position", nullable = false)
  private SubtitlePosition position = SubtitlePosition.BOTTOM;
  @Column(name = "bold", nullable = false)
  private boolean bold;
  @Column(name = "background_enabled", nullable = false)
  private boolean backgroundEnabled;
  @Column(name = "background_color", nullable = false, length = 7)
  private String backgroundColor = "#000000";
  @Column(name = "background_opacity", nullable = false)
  private int backgroundOpacity = 65;
  @Enumerated(EnumType.STRING)
  @Column(name = "display_mode", nullable = false)
  @ColumnDefault("'SENTENCE'")
  private SubtitleDisplayMode displayMode = SubtitleDisplayMode.SENTENCE;

  @PrePersist
  void defaults() {
    if (fontFamily == null || fontFamily.isBlank()) fontFamily = DEFAULT_FONT;
    if (textColor == null) textColor = "#FFFFFF";
    if (outlineColor == null) outlineColor = "#000000";
    if (position == null) position = SubtitlePosition.BOTTOM;
    if (backgroundColor == null) backgroundColor = "#000000";
    if (displayMode == null) displayMode = SubtitleDisplayMode.SENTENCE;
  }

  public Long getId() { return id; }
  public VideoProject getProject() { return project; }
  public void setProject(VideoProject value) { project = value; }
  public String getFontFamily() { return fontFamily; }
  public void setFontFamily(String value) { fontFamily = value; }
  public int getFontSize() { return fontSize; }
  public void setFontSize(int value) { fontSize = value; }
  public String getTextColor() { return textColor; }
  public void setTextColor(String value) { textColor = value; }
  public String getOutlineColor() { return outlineColor; }
  public void setOutlineColor(String value) { outlineColor = value; }
  public double getOutlineWidth() { return outlineWidth; }
  public void setOutlineWidth(double value) { outlineWidth = value; }
  public SubtitlePosition getPosition() { return position; }
  public void setPosition(SubtitlePosition value) { position = value; }
  public boolean isBold() { return bold; }
  public void setBold(boolean value) { bold = value; }
  public boolean isBackgroundEnabled() { return backgroundEnabled; }
  public void setBackgroundEnabled(boolean value) { backgroundEnabled = value; }
  public String getBackgroundColor() { return backgroundColor; }
  public void setBackgroundColor(String value) { backgroundColor = value; }
  public int getBackgroundOpacity() { return backgroundOpacity; }
  public void setBackgroundOpacity(int value) { backgroundOpacity = value; }
  public SubtitleDisplayMode getDisplayMode() {
    return displayMode == null ? SubtitleDisplayMode.SENTENCE : displayMode;
  }
  public void setDisplayMode(SubtitleDisplayMode value) {
    displayMode = value == null ? SubtitleDisplayMode.SENTENCE : value;
  }
}
