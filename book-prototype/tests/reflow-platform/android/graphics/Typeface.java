package android.graphics;
public class Typeface { public static final int NORMAL=0; public String family; public static Typeface create(String name, int style) { Typeface value=new Typeface(); value.family=name; return value; } }
