package com.graduation.Biosensor;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import com.graduation.Biosensor.databinding.ActivityAnalysisBinding;
import com.google.android.material.snackbar.Snackbar;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.MatOfRect;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class AnalysisActivity extends AppCompatActivity {

    private ActivityAnalysisBinding binding;
    ActivityResultLauncher<Intent> activityResultLauncher; //galeriye gitmek için // ActivityResultLauncher ifadeleri onCreate altında tanımlanmalı
    ActivityResultLauncher<String> permissionLauncher; //izin istemek için
    Bitmap selectedImage;
    SQLiteDatabase database;
    private CascadeClassifier objectCascade;
    private int currentNumber = 1; // To keep track of the current number to assign to rectangles
    private Map<Integer, Rect> numberedRectangles = new HashMap<>(); // Map to store numbers and their corresponding rectangles
    private int lastSelectedNumber = -1; // Initialize to -1 as no number is selected initially
    Mat mat; // opencv de görüntü işleyebilmek için görüntü MAT formatına çevrilmeli
    Bitmap bitmap;
    Button submitButton, analysisButton, saveButton;
    EditText numberEditText;
    private double selectedObjectBrightness = 0.0;
    private double selectedObjectSaturation = 0.0;
    private double selectedObjectHue = 0.0; // Step 1: Add global variables to store HSV values of the selected object
    ImageView imageView;
    private boolean numberMatches = false;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        //setContentView(R.layout.activity_analysis);
        binding = ActivityAnalysisBinding.inflate(getLayoutInflater());
        View view = binding.getRoot();
        setContentView(view);

        // Initialize OpenCV
        OpenCVLoader.initDebug();

        submitButton = findViewById(R.id.submitButton);
        analysisButton = findViewById(R.id.analysisButton);
        saveButton = findViewById(R.id.saveButton);
        numberEditText = findViewById(R.id.numberEditText);
        imageView = findViewById(R.id.imageView);

        submitButton.setEnabled(false);
        analysisButton.setEnabled(false); // Disable the analysis button initially
        saveButton.setEnabled(false);

        numberEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
                // No action needed before text changes
            }

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {
                // Check if the entered text is not empty
                if (charSequence.toString().trim().isEmpty()){
                    submitButton.setEnabled(false);
                    numberMatches = false; //Reset the numberMatches flag
                }else {
                    int enteredNumber = Integer.parseInt(charSequence.toString().trim());
                    Rect selectedRect = numberedRectangles.get(enteredNumber);

                    if (selectedRect != null){
                        submitButton.setEnabled(true);
                        numberMatches = true; // Set the numberMatches flag if the entered number matches an object number
                    }else {
                        submitButton.setEnabled(false);
                        numberMatches = false; // Reset the numberMatches flag if the entered number does not match an object number
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable editable) {
                // No action needed after text changes
            }
        });

        registerLauncher();

        database = this.openOrCreateDatabase("Lamp", MODE_PRIVATE, null);

        Intent intent = getIntent();
        String info = intent.getStringExtra("info");

        if(info.equals("new")){
            //new analysis
            binding.userText.setText("");
            binding.pathogenText.setText("");
            binding.yearText.setText("");
            binding.numberEditText.setText("");
            binding.numberEditText.setVisibility(View.VISIBLE);
            binding.saveButton.setVisibility(View.VISIBLE);
            binding.analysisButton.setVisibility(View.VISIBLE);
            binding.submitButton.setVisibility(View.VISIBLE);
            binding.imageView.setImageResource(R.drawable.selectimage);

        }else {
            int analysisId = intent.getIntExtra("analysisId", 0);
            binding.numberEditText.setVisibility(View.INVISIBLE);
            binding.saveButton.setVisibility(View.INVISIBLE);
            binding.analysisButton.setVisibility(View.INVISIBLE);
            binding.submitButton.setVisibility(View.INVISIBLE);

            try {
                Cursor cursor = database.rawQuery("SELECT * FROM lamp WHERE id = ?", new String[] {String.valueOf(analysisId)});
                int userNameIx = cursor.getColumnIndex("username");
                int pathogenNameIx = cursor.getColumnIndex("pathogenname");
                int yearIx = cursor.getColumnIndex("year");
                int imageIx = cursor.getColumnIndex("image");

                while (cursor.moveToNext()){
                    binding.userText.setText(cursor.getString(userNameIx));
                    binding.pathogenText.setText(cursor.getString(pathogenNameIx));
                    binding.yearText.setText(cursor.getString(yearIx));

                    byte[] bytes = cursor.getBlob(imageIx);
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    binding.imageView.setImageBitmap(bitmap);
                }
                cursor.close();

            }catch (Exception e){
                e.printStackTrace();
            }
        }
        objectCascade = new CascadeClassifier(); // Load the Haar Cascade classifier
        try {
            InputStream is = getResources().openRawResource(R.raw.cascade);
            File cascadeDir = getDir("cascade", Context.MODE_PRIVATE);
            File cascadeFile = new File(cascadeDir, "cascade.xml");
            FileOutputStream os = new FileOutputStream(cascadeFile);

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1){
                os.write(buffer, 0, bytesRead);
            }
            is.close();
            os.close();

            objectCascade.load(cascadeFile.getAbsolutePath());
            if (objectCascade.empty()){
                Log.e("OpenCV", "Failed to load cascade classifier");
            }

            cascadeDir.delete(); // Clean Up the temporary files
        }catch (IOException e){
            e.printStackTrace();
        }


        submitButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    String numberString = numberEditText.getText().toString().trim();
                    if (!numberString.isEmpty()){
                        int selectedNumber = Integer.parseInt(numberString);
                        Rect selectedRect = numberedRectangles.get(selectedNumber);

                        if (selectedRect != null){
                            //Önceki yeşil ve kırmızı dikdörtgenler varsa temizle
                            resetOtherObjectColors();

                            if (lastSelectedNumber != -1){
                                //Önceki seçili nesne rengini turuncuya sıfırla
                                Rect lastSelectedRect = numberedRectangles.get(lastSelectedNumber);
                                if (lastSelectedRect != null){
                                    Imgproc.rectangle(mat, lastSelectedRect.tl(), lastSelectedRect.br(), new Scalar(255, 165, 0), 2);
                                }
                            }

                            // Seçilen nesne için sarı bir dikdörtgen çiz
                            Imgproc.rectangle(mat, selectedRect.tl(), selectedRect.br(), new Scalar(255, 255, 0), 2);

                            // Seçilen nesnenin HSV değerlerini sakla
                            Mat selectedObjectMat = new Mat(mat, selectedRect);
                            Mat hsvSelectedObject = new Mat();
                            Imgproc.cvtColor(selectedObjectMat, hsvSelectedObject, Imgproc.COLOR_RGB2HSV);

                            Scalar meanColor = Core.mean(hsvSelectedObject);
                            double[] hsvValues = meanColor.val;
                            selectedObjectHue = hsvValues[0]; // Hue değerini sakla
                            selectedObjectSaturation = hsvValues[1]; // Saturation değerini sakla
                            selectedObjectBrightness = hsvValues[2]; //Value (parlaklık) değerini sakla

                            //Son seçilen numarayı güncelle
                            lastSelectedNumber = selectedNumber;

                            // Matı bitmap'e dönüştür ve ImageView'ü güncelle
                            Utils.matToBitmap(mat, bitmap);
                            imageView.setImageBitmap(bitmap);
                        }else {
                            // Girilen sayı algılanan herhangi bir nesneye karşılık gelmiyorsa hata mesajı göster
                            Toast.makeText(AnalysisActivity.this, "Girilen sayı için obje bulunamadı.", Toast.LENGTH_SHORT).show();
                        }
                    }
                }catch (Exception e){
                    e.printStackTrace();
                    Toast.makeText(AnalysisActivity.this, "An error occurred.", Toast.LENGTH_SHORT).show();
                }
                analysisButton.setEnabled(true);
            }
        });

        analysisButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (numberMatches){
                    // Seçilen nesnenin görsel değerlerini logcat'te yazdır
                    Log.d("Selected Object Values", "Hue = " + selectedObjectHue
                            + ", Saturation = " + selectedObjectSaturation + ", Brightness = " + selectedObjectBrightness);

                    for (Map.Entry<Integer, Rect> entry : numberedRectangles.entrySet()){
                        int number = entry.getKey();
                        Rect rect = entry.getValue();
                        if (number != lastSelectedNumber){
                            // Yalnızca seçilen nesne dışındaki nesneleri işle
                            Mat currentObjectMat = new Mat(mat, rect);
                            Mat hsvCurrentObject = new Mat();
                            Imgproc.cvtColor(currentObjectMat, hsvCurrentObject, Imgproc.COLOR_RGB2HSV);

                            Scalar meanColor = Core.mean(hsvCurrentObject);
                            double[] hsvValues = meanColor.val;
                            double currentObjectHue = hsvValues[0]; // Get the hue value
                            double currentObjectSaturation = hsvValues[1]; // Get the saturation value
                            double currentObjectBrightness = hsvValues[2]; // Get the value (Brightness) value

                            // Geçerli nesnenin görsel değerlerini logcat'te yazdır
                            Log.d("Object Values" , "Object " + number + ": Hue = " + currentObjectHue + ", Saturation = " + currentObjectSaturation + ", Brightness = " + currentObjectBrightness);

                            //HSV değerlerini karşılaştırın ve dikdörtgen renklerini değiştir
                            double hueDifference = Math.abs(currentObjectHue - selectedObjectHue);
                            double saturationDifference = Math.abs(currentObjectSaturation - selectedObjectSaturation);
                            double brightnessDifference = Math.abs(currentObjectBrightness - selectedObjectBrightness);

                            if (hueDifference < 3.69 && saturationDifference < 10.0 && brightnessDifference < 18.0){
                                // Seçilen nesneye benzer HSV'ye sahip nesneler yeşile döner
                                Imgproc.rectangle(mat, rect.tl(), rect.br(), new Scalar(0, 255, 0), 2);
                            }else {
                                // Diğer nesneler kırmızı olur
                                Imgproc.rectangle(mat, rect.tl(), rect.br(), new Scalar(255, 0, 0), 2);
                            }
                        }
                    }

                    Utils.matToBitmap(mat, bitmap); // Matı bitmap'e dönüştür ve ImageView'ü güncelle
                    imageView.setImageBitmap(bitmap); // imageView'ı değiştirilen bitmap ile güncelle
                    saveButton.setEnabled(true); // Analiz tamamlandıktan sonra kaydet düğmesini etkinleştir

                }else {
                    Toast.makeText(AnalysisActivity.this, "Girilen sayı için obje bulunamadı.", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    public void save(View view){

        String userName = binding.userText.getText().toString();
        String pathogenName = binding.pathogenText.getText().toString();
        String year = binding.yearText.getText().toString();

        // Gerekli tüm alanların doldurulup doldurulmadığını ve analizin yapılıp yapılmadığını kontrol edin
        if (userName.isEmpty() || pathogenName.isEmpty() || year.isEmpty()){
            Toast.makeText(this, "Lütfen kullanıcı bilgilerini eksiksiz girin.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (lastSelectedNumber == -1){
            Toast.makeText(AnalysisActivity.this, "Lütfen kaydetmeden önce nesne seçin ve analiz edin.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Şu anda görüntülenen ve işlenen görüntünün bir kopyasını oluştur
        Bitmap displayedImage = Bitmap.createBitmap(imageView.getWidth(), imageView.getHeight(), Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(displayedImage);
        imageView.draw(canvas);

        // Görüntülenen görüntüyü yeniden boyutlandırın ve kaydetmek için sıkıştırın
        Bitmap smallDisplayedImage = makeSmallerImage(displayedImage, 250);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        smallDisplayedImage.compress(Bitmap.CompressFormat.PNG, 50, outputStream);
        byte[] byteArray = outputStream.toByteArray();

        try {
            database.execSQL("CREATE TABLE IF NOT EXISTS lamp (id INTEGER PRIMARY KEY, username VARCHAR, pathogenname VARCHAR, year VARCHAR, image BLOB)");

            String sqlString = "INSERT INTO lamp (username, pathogenname, year, image) VALUES (?, ?, ?, ?)"; // kullanıcıdan alınan değerleri veritabanı değişkenkeriyle eşleştirmek
            SQLiteStatement sqLiteStatement = database.compileStatement(sqlString);
            sqLiteStatement.bindString(1, userName);
            sqLiteStatement.bindString(2, pathogenName);
            sqLiteStatement.bindString(3, year);
            sqLiteStatement.bindBlob(4, byteArray);
            sqLiteStatement.execute();

        }catch (Exception e){
            e.printStackTrace();
        }
        Intent intent = new Intent(AnalysisActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP); // önceki tüm aktiviteleri kapatır
        startActivity(intent);
    }

    public Bitmap

    makeSmallerImage(Bitmap image, int maximumsSize){ // Resim boyutlandırma metodu, büyük boyutlu resimler kayıt edilirken veritabanında çıkabilecek sorunları engeller
        int width = image.getWidth();
        int height = image.getHeight();

        float bitmapRatio = (float) width / (float) height;

        if (bitmapRatio > 1){
            // landscape, yatay resim
            width = maximumsSize;
            height = (int) (width / bitmapRatio);
        }else {
            // portrait, dikey resim
            height = maximumsSize;
            width = (int) (height * bitmapRatio);
        }

        return image.createScaledBitmap(image, width, height, true);
    }

    public void selectImage(View view){
        if(ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED){
            if(ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.READ_EXTERNAL_STORAGE)){
                Snackbar.make(view, "Permission need for gallery", Snackbar.LENGTH_INDEFINITE).setAction("Give Permission", new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        // request permission
                        permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE);
                    }
                }).show(); //snackbar tıklanabilir mesaj kutusudur, bu mesaj kutusunun gösterimine android karar verir, bazı model cihazlarda açıklayıcı gösterim zorunludur
            }else {
                //henüz izin verilmemiş, izin istenecek, request permission
                permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE);
            }

        }else {
            // izin verilmiş, galeriye gidilmeli
            Intent intentToGallery = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            activityResultLauncher.launch(intentToGallery); // izin verilirse galeriye git
        }
    }

    private void registerLauncher(){

        activityResultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), new ActivityResultCallback<ActivityResult>() {
            @Override
            public void onActivityResult(ActivityResult result) {
                if (result.getResultCode() == RESULT_OK){
                    Intent intentFromResult = result.getData();
                    if (intentFromResult != null){
                        Uri imageData = intentFromResult.getData(); // Uri: galeride seçilen fotonun adresi

                        try {
                            if (Build.VERSION.SDK_INT >= 28){ //versiyonu 28 den yukarıda olan telefonlarda geçerli, kullanılma sebebi getBitmap eski bir teknoloji
                                ImageDecoder.Source source = ImageDecoder.createSource(AnalysisActivity.this.getContentResolver(), imageData);
                                selectedImage = ImageDecoder.decodeBitmap(source);

                            }else {
                                selectedImage = MediaStore.Images.Media.getBitmap(AnalysisActivity.this.getContentResolver(), imageData);
                            }
                            performImageOperations(selectedImage); //Perform operations on the image
                        } catch (Exception e){
                            e.printStackTrace(); // uygulamanın çökmesini engeller, e.printstaketrace den nerede hata olduğu görülebilir
                        }
                    }
                }
            }
        });

        permissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), new ActivityResultCallback<Boolean>() {
            @Override
            public void onActivityResult(Boolean result) {
                if (result){
                    //İzin verildi
                    Intent intentToGallery = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                    activityResultLauncher.launch(intentToGallery); // izin verilirse bu metot çalışsın
                }else {
                    //İzin verilmedi
                    Toast.makeText(AnalysisActivity.this, "Galeriye gitmek için izin gerekiyor!", Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void performImageOperations(Bitmap image) {

        try {
            // Map ten önceki dikdörtgenleri ve sayıları temizler
            numberedRectangles.clear();
            lastSelectedNumber = -1;

            // Bitmap'i istenen formata dönüştür (RGB_565)
            Bitmap argbBitmap = image.copy(Bitmap.Config.RGB_565, true);

            // ARGB Bitmap'i Mat'a Dönüştürür
            mat = new Mat();
            Utils.bitmapToMat(argbBitmap, mat);
            MatOfRect objects = new MatOfRect();
            objectCascade.detectMultiScale(mat, objects);

            // Yeni nesneleri algılamadan önce currentNumber'ı sıfırlayın
            currentNumber = 1;

            for (Rect rect : objects.toArray()) {
                // Algılanan nesne için turuncu bir dikdörtgen çiz
                Imgproc.rectangle(mat, rect.tl(), rect.br(), new Scalar(255, 165, 0), 3);

                // Numaralandırılmış dikdörtgeni map te sakla
                numberedRectangles.put(currentNumber, rect);

                // Bir sonraki nesne için geçerli sayıyı artır
                currentNumber++;
            }
            // Initialize the bitmap object here
            bitmap = Bitmap.createBitmap(mat.cols(), mat.rows(), Bitmap.Config.RGB_565);

            // Turuncu dikdörtgenleri çizdikten sonra dikdörtgenlerin yanında nesne numaralarını göster
            drawObjectNumbers();

            // Matı bitmap'e dönüştürün ve ImageView ü güncelle
            Utils.matToBitmap(mat, bitmap);
            binding.imageView.setImageBitmap(bitmap);
        }catch (Exception e){
            e.printStackTrace();
            // Handle any exceptions that might occur during image processing
        }
    }

    private void drawObjectNumbers() {
        for (Map.Entry<Integer, Rect> entry : numberedRectangles.entrySet()) {
            int number = entry.getKey();
            Rect rect = entry.getValue();
            Point topLeft = new Point(rect.x, rect.y - 10); // Slightly above the rectangle
            String text = String.valueOf(number);

            // Draw the object number in white
            Imgproc.putText(mat, text, topLeft, Imgproc.FONT_HERSHEY_SIMPLEX, 2, new Scalar(255, 255, 255), 3);

        }
    }

    private void resetOtherObjectColors(){
        for (Map.Entry<Integer, Rect> entry : numberedRectangles.entrySet()){
            int number = entry.getKey();
            Rect rect = entry.getValue();
            if (number != lastSelectedNumber){
                //Reset the color of the object to orange
                Imgproc.rectangle(mat, rect.tl(), rect.br(), new Scalar(255, 165, 0), 2);
            }
        }
    }

}
