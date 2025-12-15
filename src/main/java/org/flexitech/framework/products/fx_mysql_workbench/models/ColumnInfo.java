package org.flexitech.framework.products.fx_mysql_workbench.models;


/**
 * Column metadata information
 */
public class ColumnInfo {
    private String name;
    private String type;
    private int size;
    private int scale;
    private boolean nullable;
    private boolean primaryKey;
    private boolean autoIncrement;
    private boolean unique;
    private String defaultValue;
    private String comment;
    private int position;
    private String collation;
    private String extra;

    // Constructor
    public ColumnInfo() {
    }

    public ColumnInfo(String name, String type) {
        this.name = name;
        this.type = type;
    }

    public ColumnInfo(String name, String type, int size, boolean nullable, boolean primaryKey) {
        this.name = name;
        this.type = type;
        this.size = size;
        this.nullable = nullable;
        this.primaryKey = primaryKey;
    }

    // Getters and Setters
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public int getScale() {
        return scale;
    }

    public void setScale(int scale) {
        this.scale = scale;
    }

    public boolean isNullable() {
        return nullable;
    }

    public void setNullable(boolean nullable) {
        this.nullable = nullable;
    }

    public boolean isPrimaryKey() {
        return primaryKey;
    }

    public void setPrimaryKey(boolean primaryKey) {
        this.primaryKey = primaryKey;
    }

    public boolean isAutoIncrement() {
        return autoIncrement;
    }

    public void setAutoIncrement(boolean autoIncrement) {
        this.autoIncrement = autoIncrement;
    }

    public boolean isUnique() {
        return unique;
    }

    public void setUnique(boolean unique) {
        this.unique = unique;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public String getCollation() {
        return collation;
    }

    public void setCollation(String collation) {
        this.collation = collation;
    }

    public String getExtra() {
        return extra;
    }

    public void setExtra(String extra) {
        this.extra = extra;
    }

    // Utility methods
    public String getFullType() {
        if (size > 0) {
            if (scale > 0) {
                return type + "(" + size + "," + scale + ")";
            }
            return type + "(" + size + ")";
        }
        return type;
    }

    public boolean isNumeric() {
        String typeLower = type.toLowerCase();
        return typeLower.contains("int") || 
               typeLower.contains("decimal") || 
               typeLower.contains("float") || 
               typeLower.contains("double") || 
               typeLower.contains("bit") ||
               typeLower.contains("tinyint") ||
               typeLower.contains("smallint") ||
               typeLower.contains("mediumint") ||
               typeLower.contains("bigint") ||
               typeLower.contains("numeric");
    }

    public boolean isString() {
        String typeLower = type.toLowerCase();
        return typeLower.contains("char") || 
               typeLower.contains("text") || 
               typeLower.contains("enum") || 
               typeLower.contains("set");
    }

    public boolean isDate() {
        String typeLower = type.toLowerCase();
        return typeLower.contains("date") || 
               typeLower.contains("time") || 
               typeLower.contains("year");
    }

    public boolean isBoolean() {
        String typeLower = type.toLowerCase();
        return typeLower.contains("bool") || typeLower.equals("tinyint(1)");
    }

    public boolean isBinary() {
        String typeLower = type.toLowerCase();
        return typeLower.contains("blob") || typeLower.contains("binary");
    }

    // For display purposes
    public String getDisplayType() {
        StringBuilder display = new StringBuilder(type);
        if (size > 0) {
            display.append("(").append(size);
            if (scale > 0) {
                display.append(",").append(scale);
            }
            display.append(")");
        }
        
        if (primaryKey) {
            display.append(" PK");
        }
        if (autoIncrement) {
            display.append(" AI");
        }
        if (unique) {
            display.append(" UNIQUE");
        }
        if (!nullable) {
            display.append(" NOT NULL");
        }
        
        return display.toString();
    }

    @Override
    public String toString() {
        return "ColumnInfo{" +
                "name='" + name + '\'' +
                ", type='" + type + '\'' +
                ", size=" + size +
                ", nullable=" + nullable +
                ", primaryKey=" + primaryKey +
                ", autoIncrement=" + autoIncrement +
                '}';
    }

    // Builder pattern for fluent creation
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private ColumnInfo columnInfo = new ColumnInfo();

        public Builder name(String name) {
            columnInfo.name = name;
            return this;
        }

        public Builder type(String type) {
            columnInfo.type = type;
            return this;
        }

        public Builder size(int size) {
            columnInfo.size = size;
            return this;
        }

        public Builder scale(int scale) {
            columnInfo.scale = scale;
            return this;
        }

        public Builder nullable(boolean nullable) {
            columnInfo.nullable = nullable;
            return this;
        }

        public Builder primaryKey(boolean primaryKey) {
            columnInfo.primaryKey = primaryKey;
            return this;
        }

        public Builder autoIncrement(boolean autoIncrement) {
            columnInfo.autoIncrement = autoIncrement;
            return this;
        }

        public Builder unique(boolean unique) {
            columnInfo.unique = unique;
            return this;
        }

        public Builder defaultValue(String defaultValue) {
            columnInfo.defaultValue = defaultValue;
            return this;
        }

        public Builder comment(String comment) {
            columnInfo.comment = comment;
            return this;
        }

        public Builder position(int position) {
            columnInfo.position = position;
            return this;
        }

        public ColumnInfo build() {
            return columnInfo;
        }
    }
}
