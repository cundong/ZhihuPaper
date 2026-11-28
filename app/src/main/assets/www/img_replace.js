function img_replace(source, replaceSource) {
    $('img[zhimg-src*="'+source+'"]').each(function () {
        $(this).attr('src', replaceSource);
    });
}

function img_replace_by_url(url) {
	var objs = document.getElementsByTagName("img"); 

	for(var i=0;i<objs.length;i++) {
		var imgSrc = objs[i].getAttribute("src_link");     
		var imgOriSrc = objs[i].getAttribute("ori_link");  
		if (imgOriSrc === url && objs[i].naturalWidth === 0) {
   			objs[i].setAttribute("src",imgSrc);
		}	
	}
}

function img_replace_all() {
	
	var result = '';
	
	var objs = document.getElementsByTagName("img"); 
	for(var i=0;i<objs.length;i++) {    
		var imgSrc = objs[i].getAttribute("src_link");     
		objs[i].setAttribute("src", imgSrc );
		
		result = result + imgSrc;
		result = result + ","; 
	}
	
	return result;
}

function openImage(url) {
	window.location.href = 'zhihupaper-image://open?file=' + encodeURIComponent(url);
}
