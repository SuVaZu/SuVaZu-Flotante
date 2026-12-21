package mx.suvazu.flotante;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.List;

/** Private files, made readable only to apps chosen explicitly by the user via URI grants. */
public final class LibraryFilesProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File checked(Uri uri)throws FileNotFoundException{
        List<String> p=uri.getPathSegments();if(p.size()!=3)throw new FileNotFoundException();
        try{File f=ReplyLibrary.file(getContext(),p.get(0));if(!f.isFile())throw new FileNotFoundException();return f;}catch(IllegalArgumentException e){throw new FileNotFoundException();}
    }
    @Override public String getType(Uri uri){List<String> p=uri.getPathSegments();if(p.size()!=3)return "application/octet-stream";String m=p.get(2);return m.startsWith("image/")||m.equals("application/pdf")?m:"application/octet-stream";}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
        try{File f=checked(uri);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
            MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++)if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=uri.getPathSegments().get(1);else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();c.addRow(row);return c;
        }catch(FileNotFoundException e){return null;}
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException("Solo lectura");return ParcelFileDescriptor.open(checked(uri),ParcelFileDescriptor.MODE_READ_ONLY);}
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException();}
}
