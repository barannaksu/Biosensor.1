package com.graduation.Biosensor;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import com.graduation.Biosensor.databinding.ActivityMainBinding;

import org.opencv.android.OpenCVLoader;

import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    ArrayList<Analysis> analysisArrayList; // Recylerview da verileri depolayan dizi
    AnalysisAdapter analysisAdapter; //Recylerview a analysisArrayList verilerini bağlar

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        //setContentView(R.layout.activity_main);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        View view = binding.getRoot();
        setContentView(view);

        if(!OpenCVLoader.initDebug()){
            OpenCVLoader.initDebug();
        }

        analysisArrayList = new ArrayList<>();

        binding.recyclerView.setLayoutManager(new LinearLayoutManager(this));
        analysisAdapter = new AnalysisAdapter(analysisArrayList);
        binding.recyclerView.setAdapter(analysisAdapter);

        showData();
    }

    private void showData(){ // database kullanılırken try-catch kullanmak mantıklı, olası hatalardan dolayı
        try {
            SQLiteDatabase sqLiteDatabase = this.openOrCreateDatabase("Lamp", MODE_PRIVATE, null);

            Cursor cursor = sqLiteDatabase.rawQuery("SELECT * FROM lamp", null);
            int userNameIx = cursor.getColumnIndex("username");
            int idIx = cursor.getColumnIndex("id");

            while (cursor.moveToNext()){
                String name = cursor.getString(userNameIx);
                int id = cursor.getInt(idIx);
                Analysis analysis = new Analysis(name, id);
                analysisArrayList.add(analysis);
            }
            analysisAdapter.notifyDataSetChanged();
            cursor.close();
        }catch (Exception e){
            e.printStackTrace();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater menuInflater = getMenuInflater();
        menuInflater.inflate(R.menu.add_menu, menu); //2. yazılan menu, metotun parantez içinde verilen 2. ifadesidir
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {//analysis activitiy sınıfına geçer
        if (item.getItemId() == R.id.add_analysis){
            Intent intent = new Intent(this, AnalysisActivity.class);
            intent.putExtra("info", "new");
            startActivity(intent);
        } else if (item.getItemId() == R.id.information) {
            Intent intent = new Intent(this, InformationActivity.class);
            startActivity(intent);
        }

        return super.onOptionsItemSelected(item);
    }
}
