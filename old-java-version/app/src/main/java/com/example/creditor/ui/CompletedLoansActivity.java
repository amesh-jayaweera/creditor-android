package com.example.creditor.ui;

import android.app.ProgressDialog;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;

import com.example.creditor.R;
import com.example.creditor.dto.Loan;
import com.example.creditor.recyclerView.adapter.CompletedRecycleViewAdapter;
import com.example.creditor.util.DatabaseHandler;
import com.example.creditor.util.LoanStatus;

import java.util.List;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class CompletedLoansActivity extends AppCompatActivity implements CompletedRecycleViewAdapter.LoanListener {

    private static final String TAG = "CompletedLoansActivity";
    private Toolbar toolbar;
    private  RecyclerView recyclerView;
    private DatabaseHandler db;
    private List<Loan> loanList;
    private ProgressDialog progress;
    private static final int TIME_OUT = 1000;
    private SearchView searchView;
    private CompletedRecycleViewAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_completed_loans);

        toolbar = (Toolbar) findViewById(R.id.toolbar_completed);
        toolbar.setTitle("Completed");
        this.toolbar.setTitleTextAppearance(this,R.style.ActionBarTitle);
        // Setting toolbar as the ActionBar with setSupportActionBar() call
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        recyclerView = findViewById(R.id.recycler_view_completed_loans);

        searchView = (SearchView) findViewById(R.id.search_view);
        searchView.setMaxWidth(Integer.MAX_VALUE);

        this.toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchView.setIconified(true);
                db.close();
                finish();
            }
        });

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                return false;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                adapter.getFilter().filter(newText);
                return false;
            }
        });

        this.db = new DatabaseHandler(this);
        loanList = this.db.getLoansByStatus(LoanStatus.COMPLETED);
        loadRecyclerView();
    }


    void loadRecyclerView() {
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CompletedRecycleViewAdapter(loanList,this);
        recyclerView.setAdapter(adapter);
    }

    @Override
    public void removeLoan(int i) {
        progress = new ProgressDialog(this);
        progress.setTitle(getString(R.string.deleting));
        progress.setMessage(getString(R.string.deleting_msg));
        progress.setProgressStyle(ProgressDialog.STYLE_SPINNER);
        progress.setIndeterminate(true);
        progress.show();

        this.db.deleteLoan(this.loanList.get(i).getId());
        this.loanList.remove(i);
        loadRecyclerView();

        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                progress.dismiss();
            }
        }, TIME_OUT);

    }

    @Override
    public void onBackPressed() {
        db.close();
        finish();
    }
}

