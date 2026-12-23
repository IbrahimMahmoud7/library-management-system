package com.example.librarymanagementsystem;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class MemberSignUpActivity extends AppCompatActivity {
    private DatabaseHelper db;
    private TextInputLayout nameLayout, emailLayout, phoneLayout, passwordLayout, confirmLayout;
    private TextInputEditText name, email, phone, password, confirm;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_member_signup);
        db = DatabaseHelper.getInstance(this);
        nameLayout=findViewById(R.id.signup_til_name); emailLayout=findViewById(R.id.signup_til_email);
        phoneLayout=findViewById(R.id.signup_til_phone); passwordLayout=findViewById(R.id.signup_til_password);
        confirmLayout=findViewById(R.id.signup_til_confirm);
        name=findViewById(R.id.signup_name); email=findViewById(R.id.signup_email); phone=findViewById(R.id.signup_phone);
        password=findViewById(R.id.signup_password); confirm=findViewById(R.id.signup_confirm);
        ((MaterialButton)findViewById(R.id.btn_create_account)).setOnClickListener(v -> register());
        ((MaterialButton)findViewById(R.id.btn_signup_back)).setOnClickListener(v -> finish());
    }
    private String value(TextInputEditText field) { return field.getText()==null ? "" : field.getText().toString().trim(); }
    private void register() {
        nameLayout.setError(null); emailLayout.setError(null); phoneLayout.setError(null); passwordLayout.setError(null); confirmLayout.setError(null);
        String n=value(name), e=value(email), ph=value(phone), pw=password.getText()==null?"":password.getText().toString(), cp=confirm.getText()==null?"":confirm.getText().toString();
        boolean valid=true;
        if(n.isEmpty()){nameLayout.setError(getString(R.string.error_name_required));valid=false;}
        if(e.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(e).matches()){emailLayout.setError(getString(R.string.signup_email_invalid));valid=false;}
        if(ph.isEmpty() || !Patterns.PHONE.matcher(ph).matches()){phoneLayout.setError(getString(R.string.signup_phone_invalid));valid=false;}
        if(pw.length()<6){passwordLayout.setError(getString(R.string.signup_password_short));valid=false;}
        if(!pw.equals(cp)){confirmLayout.setError(getString(R.string.signup_password_mismatch));valid=false;}
        if(!valid)return;
        long id=db.registerMember(n,e,ph,pw);
        if(id<=0){Toast.makeText(this,R.string.signup_failed,Toast.LENGTH_LONG).show();return;}
        Toast.makeText(this,getString(R.string.signup_success_member_id,(int)id),Toast.LENGTH_LONG).show();
        Session.startMember(this,(int)id,n);
        Intent i=new Intent(this,MemberHomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i); finish();
    }
}
